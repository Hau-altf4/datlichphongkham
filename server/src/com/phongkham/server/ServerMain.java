package com.phongkham.server;

import org.json.JSONObject;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.GraphicsEnvironment;
import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class ServerMain {
    private static final int MAX_REQUEST_BYTES = 64 * 1024;
    private static final int TIMEOUT_MS = configured("CLINIC_TIMEOUT_MS", 60000, 1000, 300000);
    private static final int BACKLOG = configured("CLINIC_QUEUE", 32, 4, 128);
    private static final Set<String> FILE_DOWNLOAD_ACTIONS = Set.of("DOWNLOAD_RECORD_FILE", "DOWNLOAD_REPORT_FILE");

    private static final AtomicBoolean RUNNING = new AtomicBoolean(false);
    private static volatile String bindHost = "0.0.0.0";
    private static volatile int activePort = 8888;
    private static volatile ServerSocket activeListener;
    private static volatile ThreadPoolExecutor activeWorkers;
    private static volatile ClinicJobs activeJobs;

    public static void main(String[] args) throws Exception {
        boolean noGui = false;
        if (args.length != 0) {
            if (args.length == 1 && "--nogui".equalsIgnoreCase(args[0])) {
                noGui = true;
            } else {
                ClinicBackup.run(args);
                return;
            }
        }
        String host = System.getenv().getOrDefault("CLINIC_BIND_HOST", "0.0.0.0");
        int port = Integer.parseInt(System.getenv().getOrDefault("CLINIC_PORT", "8888"));
        boolean tls = Boolean.parseBoolean(System.getenv().getOrDefault("CLINIC_TLS", "false"));
        if ("production".equalsIgnoreCase(System.getenv("CLINIC_PROFILE"))
                && (!tls || System.getenv("CLINIC_TEST_OTP_DIR") != null)) {
            throw new IllegalArgumentException("Môi trường vận hành yêu cầu TLS và kênh OTP đã cấu hình phù hợp.");
        }

        ClinicServerMonitor.appendSystemLog("Khởi động Hệ thống quản lý Phòng khám Lê Lợi (TCP Server)");
        ServerDatabase.init();
        ClinicServerMonitor.appendSystemLog("Kết nối CSDL: " + ClinicStore.displayDatabaseUrl());
        bindHost = host;
        activePort = port;

        if (!noGui && !GraphicsEnvironment.isHeadless()) {
            SwingUtilities.invokeLater(() -> {
                try {
                    for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                        if ("Nimbus".equals(info.getName())) {
                            UIManager.setLookAndFeel(info.getClassName());
                            break;
                        }
                    }
                } catch (Exception ignored) {}
                ClinicServerFrame frame = new ClinicServerFrame(host, port, tls);
                frame.setVisible(true);
            });
            startServerAsync(host, port, tls);
        } else {
            runServerLoop(host, port, tls);
        }
    }

    static boolean isServerRunning() {
        return RUNNING.get();
    }

    static String currentBindHost() {
        return bindHost;
    }

    static int currentPort() {
        return activePort;
    }

    static synchronized void startServerAsync(String host, int port, boolean tls) {
        if (RUNNING.get()) return;
        bindHost = host;
        activePort = port;
        Thread serverThread = new Thread(() -> {
            try {
                runServerLoop(host, port, tls);
            } catch (Exception e) {
                ClinicServerMonitor.recordError(host, "INTERNAL_ERROR", "SERVER_START", "-",
                        "Không thể mở cổng TCP " + port + ": " + e.getMessage());
                System.err.println("Không thể mở máy chủ TCP: " + e.getMessage());
            }
        }, "clinic-tcp-acceptor");
        serverThread.setDaemon(false);
        serverThread.start();
    }

    static synchronized void stopServer() {
        RUNNING.set(false);
        try {
            if (activeListener != null && !activeListener.isClosed()) {
                activeListener.close();
            }
        } catch (IOException ignored) {}
        if (activeJobs != null) {
            try { activeJobs.close(); } catch (Exception ignored) {}
            activeJobs = null;
        }
        if (activeWorkers != null) {
            activeWorkers.shutdownNow();
            activeWorkers = null;
        }
        ClinicServerMonitor.appendSystemLog("Đã dừng lắng nghe cổng TCP " + activePort);
    }

    private static void runServerLoop(String host, int port, boolean tls) throws IOException {
        int threads = configured("CLINIC_WORKERS", 16, 1, 64);
        ThreadPoolExecutor workers = new ThreadPoolExecutor(threads, threads, 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(BACKLOG));
        ClinicMetrics.usePool(workers);
        try (ServerSocket listener = ClinicTransport.listener(host, tls); ClinicJobs jobs = new ClinicJobs()) {
            listener.setReuseAddress(true);
            listener.bind(new InetSocketAddress(host, port), BACKLOG);
            bindHost = host;
            activePort = port;
            activeListener = listener;
            activeWorkers = workers;
            activeJobs = jobs;
            RUNNING.set(true);
            String msg = "Server đang lắng nghe cổng TCP " + port + " (ServerSocket " + host + ":" + port
                    + ") · LAN: " + ClinicServerMonitor.detectLanIps();
            System.out.println(msg);
            ClinicServerMonitor.appendSystemLog(msg);
            while (RUNNING.get()) {
                Socket socket;
                try {
                    socket = listener.accept();
                } catch (IOException e) {
                    if (!RUNNING.get()) break;
                    throw e;
                }
                try {
                    workers.execute(() -> serve(socket));
                } catch (RejectedExecutionException e) {
                    ClinicMetrics.rejectedConnection();
                    ClinicServerMonitor.recordError(
                            socket.getInetAddress().getHostAddress(),
                            "RATE_LIMIT",
                            "TCP_ACCEPT",
                            "-",
                            "Hàng đợi kết nối đầy, đã từ chối socket."
                    );
                    socket.close();
                }
            }
        } finally {
            RUNNING.set(false);
            workers.shutdownNow();
            activeListener = null;
            activeWorkers = null;
            activeJobs = null;
        }
    }

    private static int configured(String name, int fallback, int minimum, int maximum) {
        int value = Integer.parseInt(System.getenv().getOrDefault(name, String.valueOf(fallback)));
        if (value < minimum || value > maximum) throw new IllegalArgumentException(name + " ngoài giới hạn.");
        return value;
    }

    static void serve(Socket connection) {
        String clientIp = connection.getInetAddress() != null ? connection.getInetAddress().getHostAddress() : "unknown";
        ClinicServerMonitor.ActiveSocketSession session = ClinicServerMonitor.onSocketOpened(connection);

        try (Socket socket = connection) {
            if (ClinicServerMonitor.isIpLocked(clientIp)) {
                ClinicServerMonitor.recordError(clientIp, "IP_BLOCKED", "TCP_CONNECT", "-",
                        "Từ chối kết nối do IP đang bị khóa (LOCK).");
                BufferedWriter blockedOut = new BufferedWriter(new OutputStreamWriter(
                        socket.getOutputStream(), StandardCharsets.UTF_8));
                JSONObject blocked = ClinicProtocol.envelope("",
                        ClinicProtocol.error("FORBIDDEN", "Địa chỉ IP của bạn đang bị khóa bởi quản trị máy chủ."));
                String payload = blocked.toString();
                blockedOut.write(payload);
                blockedOut.write('\n');
                blockedOut.flush();
                ClinicServerMonitor.recordOutboundPacket(session, "RESPONSE", "TCP_CONNECT",
                        payload.getBytes(StandardCharsets.UTF_8).length, payload);
                return;
            }

            socket.setSoTimeout(TIMEOUT_MS);
            InputStream in = socket.getInputStream();
            OutputStream rawOut = socket.getOutputStream();
            BufferedWriter out = new BufferedWriter(new OutputStreamWriter(rawOut, StandardCharsets.UTF_8));

            while (!socket.isClosed()) {
                String line;
                try {
                    line = readLine(in);
                } catch (SocketTimeoutException idle) {
                    return;
                }
                if (line == null) return;

                long started = System.nanoTime();
                int inBytes = line.getBytes(StandardCharsets.UTF_8).length;
                String action = "-";
                String requestId = "";
                String account = "";
                String role = "";
                String maskedReq = ClinicServerMonitor.maskJson(line);

                try {
                    String trimmed = line.trim();
                    if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
                        ClinicServerMonitor.recordInboundPacket(session, "-", inBytes, line);
                        throw new IllegalArgumentException("Khung JSON không hợp lệ");
                    }
                    JSONObject req = new JSONObject(line);
                    action = req.optString("action", "-");
                    requestId = req.optString("requestId", "");
                    ClinicServerMonitor.updateSessionToken(session, req.optString("token", ""));
                    ClinicServerMonitor.recordInboundPacket(session, action, inBytes, line);

                    JSONObject tokenActor = ClinicProtocol.sessionActor(req.optString("token"));
                    if (tokenActor != null) {
                        account = tokenActor.optString("email", tokenActor.optString("phone"));
                        role = tokenActor.optString("role");
                    }

                    JSONObject response = ClinicProtocol.handle(req, clientIp);
                    ClinicServerMonitor.updateSessionToken(session, response.optString("token", ""));
                    JSONObject userObj = response.optJSONObject("user");
                    if (userObj != null) {
                        account = userObj.optString("email", userObj.optString("fullName"));
                        role = userObj.optString("role");
                    }
                    ClinicServerMonitor.updateSessionIdentity(session, account, role);

                    long elapsedMs = Math.max(1, (System.nanoTime() - started) / 1_000_000);
                    boolean ok = "SUCCESS".equals(response.optString("status"));

                    if (FILE_DOWNLOAD_ACTIONS.contains(action) && ok) {
                        JSONObject fileData = response.optJSONObject("data");
                        String fileName = fileData != null ? fileData.optString("fileName", "export.txt") : "export.txt";
                        String fileContent = fileData != null ? fileData.optString("fileContent", "") : "";
                        byte[] bytes = fileContent.getBytes(StandardCharsets.UTF_8);
                        String header = "FILE:" + fileName + ":" + bytes.length + ":" + requestId + "\n";
                        rawOut.write(header.getBytes(StandardCharsets.UTF_8));
                        rawOut.write(bytes);
                        rawOut.flush();
                        ClinicServerMonitor.recordOutboundPacket(session, "FILE", action, bytes.length,
                                "{\"fileName\":\"" + fileName + "\",\"bytes\":" + bytes.length + "}");
                        ClinicServerMonitor.recordActionOutcome(session, clientIp, account, role, action, requestId,
                                true, elapsedMs, "OK", "Truyền tệp " + fileName, maskedReq, true);
                        continue;
                    }

                    String respStr = response.toString();
                    out.write(respStr);
                    out.write('\n');
                    out.flush();
                    int outBytes = respStr.getBytes(StandardCharsets.UTF_8).length;
                    boolean isUpload = "UPLOAD_CLINIC_FILE".equals(action);
                    ClinicServerMonitor.recordOutboundPacket(session, isUpload ? "FILE" : "RESPONSE", action, outBytes, respStr);

                    String msg = response.optString("message", "");
                    if (msg.isEmpty() && ok && userObj != null) {
                        msg = "Xin chào " + userObj.optString("fullName");
                    }
                    ClinicServerMonitor.recordActionOutcome(session, clientIp, account, role, action, requestId,
                            ok, elapsedMs, response.optString("errorCode"), msg, maskedReq, isUpload);
                } catch (org.json.JSONException | IllegalArgumentException e) {
                    long elapsedMs = Math.max(1, (System.nanoTime() - started) / 1_000_000);
                    JSONObject response = ClinicProtocol.envelope(requestId,
                            ClinicProtocol.error("VALIDATION_ERROR", "Thông điệp JSON không hợp lệ."));
                    String respStr = response.toString();
                    out.write(respStr);
                    out.write('\n');
                    out.flush();
                    ClinicServerMonitor.recordOutboundPacket(session, "RESPONSE", action,
                            respStr.getBytes(StandardCharsets.UTF_8).length, respStr);
                    ClinicServerMonitor.recordActionOutcome(session, clientIp, account, role, action, requestId,
                            false, elapsedMs, "VALIDATION_ERROR",
                            "Thông điệp JSON không hợp lệ: " + e.getMessage(), maskedReq, false);
                }
            }
        } catch (java.net.ProtocolException oversizedRequest) {
            System.err.println("CLINIC_REQUEST_TOO_LARGE");
            ClinicServerMonitor.recordError(clientIp, "REQUEST_TOO_LARGE", "TCP_FRAME", "-",
                    "Gói tin vượt quá giới hạn kích thước cho phép.");
        } catch (IOException ioEx) {
            String msg = ioEx.getMessage() == null ? "Ngắt kết nối socket" : ioEx.getMessage();
            if (msg.toLowerCase(java.util.Locale.ROOT).contains("timed out")) {
                ClinicServerMonitor.recordError(clientIp, "IO_ERROR", "TCP_TIMEOUT", "-",
                        "Hết thời gian chờ đọc gói tin (SocketTimeout): " + msg);
            }
        } finally {
            ClinicServerMonitor.onSocketClosed(session);
        }
    }

    private static String readLine(InputStream input) throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        while (line.size() <= MAX_REQUEST_BYTES) {
            int next = input.read();
            if (next == -1) return null;
            if (next == '\n') return line.toString(StandardCharsets.UTF_8);
            line.write(next);
        }
        throw new java.net.ProtocolException("Thông điệp vượt kích thước tối đa");
    }
}
