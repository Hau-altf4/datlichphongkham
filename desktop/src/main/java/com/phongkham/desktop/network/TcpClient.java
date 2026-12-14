package com.phongkham.desktop.network;

import com.phongkham.desktop.config.ClientConfig;
import org.json.JSONObject;

import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.swing.SwingUtilities;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.text.SimpleDateFormat;
import java.util.Base64;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class TcpClient {
    private static final int TIMEOUT_MS = 8000;
    private static final ExecutorService NETWORK = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "clinic-desktop-tcp");
        t.setDaemon(true);
        return t;
    });
    private static final ScheduledExecutorService HEARTBEAT = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "clinic-desktop-ping");
        t.setDaemon(true);
        return t;
    });

    private static volatile String token = "";
    private static volatile Runnable sessionExpiredListener;
    private static volatile ScheduledFuture<?> pingTask;

    private static Socket persistentSocket;
    private static BufferedWriter persistentOut;
    private static BufferedReader persistentIn;
    private static String persistentHost = "";
    private static int persistentPort = -1;
    private static boolean persistentTls = false;

    private TcpClient() {}

    public interface ResponseCallback {
        void onSuccess(JSONObject response);
        void onError(String message);

        default void onError(String code, String message) {
            onError(message);
        }
    }

    public interface FileCallback {
        void onSuccess(File file);
        void onError(String message);
    }

    public static void setSessionExpiredListener(Runnable listener) {
        sessionExpiredListener = listener;
    }

    public static boolean hasSession() {
        return !token.isEmpty();
    }

    public static String getSessionToken() {
        return token;
    }

    public static void setSessionToken(String newToken) {
        token = newToken == null ? "" : newToken;
        if (token.isEmpty()) {
            stopHeartbeat();
            closePersistentSocket();
        }
    }

    public static synchronized void startHeartbeat() {
        stopHeartbeat();
        pingTask = HEARTBEAT.scheduleAtFixedRate(() -> {
            if (!hasSession()) return;
            sendRequest("SYS_PING", null, new ResponseCallback() {
                @Override public void onSuccess(JSONObject response) {}
                @Override public void onError(String message) {}
            });
        }, 3, 3, TimeUnit.SECONDS);
    }

    public static synchronized void stopHeartbeat() {
        if (pingTask != null) {
            pingTask.cancel(false);
            pingTask = null;
        }
    }

    public static void closeSession() {
        stopHeartbeat();
        if (!hasSession()) {
            closePersistentSocket();
            return;
        }
        String currentToken = token;
        token = "";
        String requestId = UUID.randomUUID().toString();
        NETWORK.execute(() -> {
            try {
                exchange(buildEnvelope(requestId, "AUTH_LOGOUT", currentToken, null));
            } catch (Exception ignored) {
            } finally {
                closePersistentSocket();
            }
        });
    }

    private static Socket connect() throws IOException {
        String host = ClientConfig.getHost();
        int port = ClientConfig.getPort();
        boolean useTls = ClientConfig.isTls();
        Socket raw = new Socket();
        try {
            raw.connect(new InetSocketAddress(host, port), TIMEOUT_MS);
            raw.setSoTimeout(TIMEOUT_MS);
            if (!useTls) return raw;
            SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
            SSLSocket secure = (SSLSocket) factory.createSocket(raw, host, port, true);
            secure.startHandshake();
            verifyPeerHost(secure.getSession().getPeerCertificates(), host);
            return secure;
        } catch (IOException | RuntimeException ex) {
            raw.close();
            throw ex;
        }
    }

    private static void verifyPeerHost(Certificate[] certs, String expectedHost) throws IOException {
        if (certs == null || certs.length == 0 || !(certs[0] instanceof X509Certificate)) {
            throw new SSLPeerUnverifiedException("Chứng chỉ máy chủ TCP không hợp lệ.");
        }
        X509Certificate leaf = (X509Certificate) certs[0];
        try {
            Collection<List<?>> sans = leaf.getSubjectAlternativeNames();
            if (sans != null) {
                for (List<?> entry : sans) {
                    if (entry != null && entry.size() >= 2 && entry.get(1) instanceof String) {
                        if (expectedHost.equalsIgnoreCase((String) entry.get(1))) return;
                    }
                }
            }
        } catch (Exception ignored) {}
        String dn = leaf.getSubjectX500Principal().getName();
        if (dn.toLowerCase(Locale.ROOT).contains("cn=" + expectedHost.toLowerCase(Locale.ROOT))) return;
        throw new SSLPeerUnverifiedException("Tên máy chủ TCP không khớp chứng chỉ: " + expectedHost);
    }

    private static void closePersistentSocket() {
        NETWORK.execute(TcpClient::closePersistentNow);
    }

    private static void closePersistentNow() {
        try {
            if (persistentSocket != null) persistentSocket.close();
        } catch (IOException ignored) {}
        persistentSocket = null;
        persistentOut = null;
        persistentIn = null;
    }

    private static void ensurePersistentConnected() throws IOException {
        String host = ClientConfig.getHost();
        int port = ClientConfig.getPort();
        boolean tls = ClientConfig.isTls();
        if (persistentSocket == null || persistentSocket.isClosed() || !persistentSocket.isConnected()
                || !host.equals(persistentHost) || port != persistentPort || tls != persistentTls) {
            closePersistentNow();
            persistentSocket = connect();
            persistentOut = new BufferedWriter(new OutputStreamWriter(persistentSocket.getOutputStream(), StandardCharsets.UTF_8));
            persistentIn = new BufferedReader(new InputStreamReader(persistentSocket.getInputStream(), StandardCharsets.UTF_8));
            persistentHost = host;
            persistentPort = port;
            persistentTls = tls;
        }
    }

    private static String exchange(String request) throws IOException {
        ensurePersistentConnected();
        try {
            persistentOut.write(request);
            persistentOut.write('\n');
            persistentOut.flush();
            String response = persistentIn.readLine();
            if (response == null) throw new EOFException("Không có phản hồi TCP");
            return response;
        } catch (IOException ex) {
            closePersistentNow();
            throw ex;
        }
    }

    public static String buildEnvelope(String requestId, String action, String requestToken, JSONObject data) {
        SimpleDateFormat utc = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT);
        utc.setTimeZone(TimeZone.getTimeZone("UTC"));
        JSONObject request = new JSONObject();
        request.put("version", 1);
        request.put("requestId", requestId);
        request.put("action", action);
        request.put("token", requestToken);
        request.put("timestamp", utc.format(new Date()));
        request.put("data", data == null ? new JSONObject() : data);
        return request.toString();
    }

    public static void sendRequest(String action, JSONObject data, ResponseCallback callback) {
        String requestToken = token;
        String requestId = UUID.randomUUID().toString();
        NETWORK.execute(() -> {
            try {
                String serialized = buildEnvelope(requestId, action, requestToken, data);
                String line;
                try {
                    line = exchange(serialized);
                } catch (IOException firstFailure) {
                    if (firstFailure instanceof javax.net.ssl.SSLException) throw firstFailure;
                    if (action.startsWith("AUTH_") && !(firstFailure instanceof EOFException)) throw firstFailure;
                    line = exchange(serialized);
                }
                JSONObject response = new JSONObject(line);
                if (!requestId.equals(response.optString("requestId"))) {
                    postUi(() -> callback.onError("INVALID_RESPONSE", "Phản hồi không khớp yêu cầu."));
                    return;
                }
                postUi(() -> {
                    if ("SUCCESS".equals(response.optString("status"))) {
                        callback.onSuccess(response);
                    } else {
                        String code = response.optString("errorCode");
                        handleUnauthenticated(code, requestToken);
                        callback.onError(code, response.optString("message", "Máy chủ không xử lý được yêu cầu."));
                    }
                });
            } catch (Exception e) {
                postUi(() -> callback.onError("NETWORK_ERROR",
                        "Không nhận được phản hồi từ máy chủ (" + ClientConfig.getHost() + ":" + ClientConfig.getPort()
                                + "). Mã yêu cầu " + requestId));
            }
        });
    }

    public static void uploadFile(String action, String fileName, byte[] bytes, ResponseCallback callback) {
        JSONObject data = new JSONObject();
        try {
            data.put("fileName", fileName);
            data.put("contentBase64", Base64.getEncoder().encodeToString(bytes));
        } catch (Exception e) {
            postUi(() -> callback.onError("VALIDATION_ERROR", "Không thể mã hóa tệp tải lên."));
            return;
        }
        sendRequest(action, data, callback);
    }

    public static void downloadFile(String action, JSONObject data, File destDir, FileCallback callback) {
        String requestToken = token;
        String requestId = UUID.randomUUID().toString();
        NETWORK.execute(() -> {
            try (Socket socket = connect()) {
                socket.setSoTimeout(10000);
                String serialized = buildEnvelope(requestId, action, requestToken, data);
                OutputStream out = socket.getOutputStream();
                InputStream in = socket.getInputStream();
                out.write((serialized + "\n").getBytes(StandardCharsets.UTF_8));
                out.flush();

                String header = readHeaderLine(in);
                if (header == null) {
                    postUi(() -> callback.onError("Không nhận được dữ liệu tệp từ máy chủ TCP."));
                    return;
                }
                if (header.startsWith("{")) {
                    JSONObject err = new JSONObject(header);
                    String code = err.optString("errorCode");
                    postUi(() -> {
                        handleUnauthenticated(code, requestToken);
                        callback.onError(err.optString("message", "Không thể tải tệp từ máy chủ."));
                    });
                    return;
                }
                if (!header.startsWith("FILE:")) {
                    postUi(() -> callback.onError("Định dạng phản hồi tệp TCP không hợp lệ."));
                    return;
                }
                String[] parts = header.split(":", 4);
                if (parts.length < 3) {
                    postUi(() -> callback.onError("Header tệp TCP không đầy đủ."));
                    return;
                }
                String safeName = new File(parts[1]).getName();
                int expectedBytes = Integer.parseInt(parts[2].trim());
                if (!destDir.exists()) destDir.mkdirs();
                File outFile = new File(destDir, safeName);
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    byte[] buf = new byte[4096];
                    int remaining = expectedBytes;
                    while (remaining > 0) {
                        int read = in.read(buf, 0, Math.min(buf.length, remaining));
                        if (read == -1) break;
                        fos.write(buf, 0, read);
                        remaining -= read;
                    }
                    if (remaining > 0) {
                        postUi(() -> callback.onError("Tệp nhận qua TCP chưa đầy đủ."));
                        return;
                    }
                }
                postUi(() -> callback.onSuccess(outFile));
            } catch (Exception e) {
                postUi(() -> callback.onError("Không thể tải tệp qua TCP Socket ("
                        + ClientConfig.getHost() + ":" + ClientConfig.getPort() + ")."));
            }
        });
    }

    private static String readHeaderLine(InputStream in) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (b != '\r') baos.write(b);
        }
        if (b == -1 && baos.size() == 0) return null;
        return new String(baos.toByteArray(), StandardCharsets.UTF_8);
    }

    private static void handleUnauthenticated(String code, String requestToken) {
        if ("UNAUTHENTICATED".equals(code) && !requestToken.isEmpty() && requestToken.equals(token)) {
            token = "";
            stopHeartbeat();
            closePersistentSocket();
            Runnable listener = sessionExpiredListener;
            if (listener != null) {
                postUi(listener);
            }
        }
    }

    private static void postUi(Runnable action) {
        if (SwingUtilities.isEventDispatchThread()) {
            action.run();
        } else {
            SwingUtilities.invokeLater(action);
        }
    }
}
