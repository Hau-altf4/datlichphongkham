package com.phongkham.server;

import org.json.JSONObject;

import javax.swing.*;
import java.awt.*;
import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class ServerMain {
    private static final int MAX_REQUEST_BYTES = 64 * 1024;
    private static final int TIMEOUT_MS = configured("CLINIC_TIMEOUT_MS", 5000, 1000, 60000);
    private static final int BACKLOG = configured("CLINIC_QUEUE", 32, 4, 128);
    private static final Set<String> FILE_DOWNLOAD_ACTIONS = Set.of("DOWNLOAD_RECORD_FILE", "DOWNLOAD_REPORT_FILE");

    private static final AtomicBoolean RUNNING = new AtomicBoolean(false);
    private static volatile String bindHost = "127.0.0.1";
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
        String host = System.getenv().getOrDefault("CLINIC_BIND_HOST", "127.0.0.1");
        int port = Integer.parseInt(System.getenv().getOrDefault("CLINIC_PORT", "8888"));
        boolean tls = Boolean.parseBoolean(System.getenv().getOrDefault("CLINIC_TLS", "false"));
        if ("production".equalsIgnoreCase(System.getenv("CLINIC_PROFILE"))
                && (!tls || System.getenv("CLINIC_TEST_OTP_DIR") != null)) {
            throw new IllegalArgumentException("Môi trường vận hành yêu cầu TLS và kênh OTP đã cấu hình phù hợp.");
        }

        ServerDatabase.init();
        bindHost = host;

        if (!noGui && !GraphicsEnvironment.isHeadless()) {
            SwingUtilities.invokeLater(() -> {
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

    static synchronized void startServerAsync(String host, int port, boolean tls) {
        if (RUNNING.get()) return;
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
        ClinicServerMonitor.appendSystemLog("[SERVER STOPPED] Đã đóng ServerSocket");
    }

    private static void runServerLoop(String host, int port, boolean tls) throws IOException {
        int threads = configured("CLINIC_WORKERS", 8, 1, 32);
        ThreadPoolExecutor workers = new ThreadPoolExecutor(threads, threads, 0, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(BACKLOG));
        ClinicMetrics.usePool(workers);
        try (ServerSocket listener = ClinicTransport.listener(host, tls); ClinicJobs jobs = new ClinicJobs()) {
            listener.setReuseAddress(true);
            listener.bind(new InetSocketAddress(host, port), BACKLOG);
            bindHost = host;
            activeListener = listener;
            activeWorkers = workers;
            activeJobs = jobs;
            RUNNING.set(true);
            String msg = "Máy chủ phòng khám đang lắng nghe tại " + host + ":" + port
                    + " (LAN: " + ClinicServerMonitor.detectLanIps() + ")";
            System.out.println(msg);
            ClinicServerMonitor.appendSystemLog("[SERVER STARTED] " + msg);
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
        int remotePort = connection.getPort();
        ClinicServerMonitor.onClientConnected(clientIp, remotePort);

        try (Socket socket = connection) {
            if (ClinicServerMonitor.isIpLocked(clientIp)) {
                ClinicServerMonitor.recordError(clientIp, "IP_BLOCKED", "TCP_CONNECT", "-",
                        "Từ chối kết nối do IP đang bị khóa (LOCK).");
                BufferedWriter blockedOut = new BufferedWriter(new OutputStreamWriter(
                        socket.getOutputStream(), StandardCharsets.UTF_8));
                JSONObject blocked = ClinicProtocol.envelope("",
                        ClinicProtocol.error("FORBIDDEN", "Địa chỉ IP của bạn đang bị khóa bởi quản trị máy chủ."));
                blockedOut.write(blocked.toString());
                blockedOut.write('\n');
                blockedOut.flush();
                return;
            }

            socket.setSoTimeout(TIMEOUT_MS);
            InputStream in = socket.getInputStream();
            OutputStream rawOut = socket.getOutputStream();
            BufferedWriter out = new BufferedWriter(new OutputStreamWriter(rawOut, StandardCharsets.UTF_8));
            for (int count = 0; count < 16; count++) {
                String line = readLine(in);
                if (line == null) return;
                long started = System.nanoTime();
                String action = "-";
                String requestId = "";
                String userLabel = null;
                JSONObject response;
                try {
                    String trimmed = line.trim();
                    if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
                        throw new IllegalArgumentException("Khung JSON không hợp lệ");
                    }
                    JSONObject req = new JSONObject(line);
                    action = req.optString("action", "-");
                    requestId = req.optString("requestId", "");
                    response = ClinicProtocol.handle(req, clientIp);
                    JSONObject userObj = response.optJSONObject("user");
                    if (userObj != null) {
                        userLabel = userObj.optString("email", userObj.optString("fullName"))
                                + " (" + userObj.optString("role") + ")";
                    }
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
                        ClinicServerMonitor.recordFilePacket(clientIp, remotePort, action, userLabel,
                                fileName, bytes.length, true, elapsedMs, "OK", requestId, "");
                        continue;
                    }

                    out.write(response.toString());
                    out.write('\n');
                    out.flush();

                    if ("UPLOAD_CLINIC_FILE".equals(action)) {
                        JSONObject fileData = response.optJSONObject("data");
                        String fName = fileData != null ? fileData.optString("fileName", "-") : "-";
                        long fSize = fileData != null ? fileData.optLong("sizeBytes", 0) : 0;
                        ClinicServerMonitor.recordFilePacket(clientIp, remotePort, action, userLabel, fName, fSize,
                                ok, elapsedMs, response.optString("errorCode"), requestId, response.optString("message"));
                    } else {
                        String summary = ok ? response.optString("message", "") : response.optString("message");
                        if (summary.length() > 80) summary = summary.substring(0, 80) + "...";
                        ClinicServerMonitor.recordStringPacket(clientIp, remotePort, action, userLabel,
                                ok, elapsedMs, response.optString("errorCode"), requestId,
                                response.optString("message"), summary);
                    }
                } catch (org.json.JSONException | IllegalArgumentException e) {
                    long elapsedMs = Math.max(1, (System.nanoTime() - started) / 1_000_000);
                    response = ClinicProtocol.envelope(requestId,
                            ClinicProtocol.error("VALIDATION_ERROR", "Thông điệp JSON không hợp lệ."));
                    out.write(response.toString());
                    out.write('\n');
                    out.flush();
                    ClinicServerMonitor.recordStringPacket(clientIp, remotePort, action, null, false, elapsedMs,
                            "VALIDATION_ERROR", requestId, "Thông điệp JSON không hợp lệ: " + e.getMessage(), "");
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
            ClinicServerMonitor.onClientDisconnected(clientIp);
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
