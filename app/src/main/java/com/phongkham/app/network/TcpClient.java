package com.phongkham.app.network;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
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
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class TcpClient {
    private static final String SERVER_HOST = com.phongkham.app.BuildConfig.CLINIC_HOST;
    private static final int SERVER_PORT = com.phongkham.app.BuildConfig.CLINIC_PORT;
    private static final int TIMEOUT_MS = 5000;
    private static final ExecutorService NETWORK = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile String token = "";
    private static volatile Context application;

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

    public static void initialize(Context context) {
        application = context.getApplicationContext();
    }

    public static boolean hasSession() {
        return !token.isEmpty();
    }

    public static void setSessionToken(String newToken) {
        token = newToken;
    }

    public static void closeSession() {
        if (!hasSession()) return;
        sendRequest("AUTH_LOGOUT", null, new ResponseCallback() {
            @Override public void onSuccess(JSONObject response) {}
            @Override public void onError(String message) {}
        });
        token = "";
    }

    private static Socket connect() throws java.io.IOException {
        Socket raw = new Socket();
        try {
            raw.connect(new InetSocketAddress(SERVER_HOST, SERVER_PORT), TIMEOUT_MS);
            raw.setSoTimeout(TIMEOUT_MS);
            if (!com.phongkham.app.BuildConfig.CLINIC_TLS) return raw;
            javax.net.ssl.SSLSocketFactory factory = (javax.net.ssl.SSLSocketFactory) javax.net.ssl.SSLSocketFactory.getDefault();
            javax.net.ssl.SSLSocket secure = (javax.net.ssl.SSLSocket) factory.createSocket(raw, SERVER_HOST, SERVER_PORT, true);
            secure.startHandshake();
            verifyPeerHost(secure.getSession().getPeerCertificates(), SERVER_HOST);
            return secure;
        } catch (java.io.IOException | RuntimeException ex) {
            raw.close();
            throw ex;
        }
    }

    private static void verifyPeerHost(Certificate[] certs, String expectedHost) throws java.io.IOException {
        if (certs == null || certs.length == 0 || !(certs[0] instanceof X509Certificate)) {
            throw new javax.net.ssl.SSLPeerUnverifiedException("Chứng chỉ máy chủ TCP không hợp lệ.");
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
        throw new javax.net.ssl.SSLPeerUnverifiedException("Tên máy chủ TCP không khớp chứng chỉ: " + expectedHost);
    }

    private static String exchange(String request) throws java.io.IOException {
        try (Socket socket = connect()) {
            BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out.write(request);
            out.write('\n');
            out.flush();
            String response = in.readLine();
            if (response == null) throw new java.io.EOFException("Không có phản hồi TCP");
            return response;
        }
    }

    private static String buildEnvelope(String requestId, String action, String requestToken, JSONObject data) throws org.json.JSONException {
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
                } catch (java.io.IOException firstFailure) {
                    if (requestToken.isEmpty() || !requestToken.equals(token) || action.startsWith("AUTH_")
                            || firstFailure instanceof javax.net.ssl.SSLException) throw firstFailure;
                    line = exchange(serialized);
                }
                JSONObject response = new JSONObject(line);
                if (!requestId.equals(response.optString("requestId"))) {
                    MAIN.post(() -> callback.onError("INVALID_RESPONSE", "Phản hồi không khớp yêu cầu."));
                    return;
                }
                MAIN.post(() -> {
                    if ("SUCCESS".equals(response.optString("status"))) {
                        callback.onSuccess(response);
                    } else {
                        String code = response.optString("errorCode");
                        handleUnauthenticated(code, requestToken);
                        callback.onError(code, response.optString("message", "Máy chủ không xử lý được yêu cầu."));
                    }
                });
            } catch (Exception e) {
                MAIN.post(() -> callback.onError("NETWORK_ERROR",
                        "Không nhận được phản hồi từ máy chủ (" + SERVER_HOST + ":" + SERVER_PORT + "). Mã yêu cầu " + requestId));
            }
        });
    }

    public static void uploadFile(String action, String fileName, byte[] bytes, ResponseCallback callback) {
        JSONObject data = new JSONObject();
        try {
            data.put("fileName", fileName);
            data.put("contentBase64", Base64.encodeToString(bytes, Base64.NO_WRAP));
        } catch (Exception e) {
            MAIN.post(() -> callback.onError("VALIDATION_ERROR", "Không thể mã hóa tệp tải lên."));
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
                    MAIN.post(() -> callback.onError("Không nhận được dữ liệu tệp từ máy chủ TCP."));
                    return;
                }
                if (header.startsWith("{")) {
                    JSONObject err = new JSONObject(header);
                    String code = err.optString("errorCode");
                    MAIN.post(() -> {
                        handleUnauthenticated(code, requestToken);
                        callback.onError(err.optString("message", "Không thể tải tệp từ máy chủ."));
                    });
                    return;
                }
                if (!header.startsWith("FILE:")) {
                    MAIN.post(() -> callback.onError("Định dạng phản hồi tệp TCP không hợp lệ."));
                    return;
                }
                String[] parts = header.split(":", 4);
                if (parts.length < 3) {
                    MAIN.post(() -> callback.onError("Header tệp TCP không đầy đủ."));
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
                        MAIN.post(() -> callback.onError("Tệp nhận qua TCP chưa đầy đủ."));
                        return;
                    }
                }
                MAIN.post(() -> callback.onSuccess(outFile));
            } catch (Exception e) {
                MAIN.post(() -> callback.onError("Không thể tải tệp qua TCP Socket (" + SERVER_HOST + ":" + SERVER_PORT + ")."));
            }
        });
    }

    private static String readHeaderLine(InputStream in) throws java.io.IOException {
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
            Context context = application;
            if (context != null) {
                new com.phongkham.app.utils.SessionManager(context).logout();
                Intent login = new Intent(context, com.phongkham.app.activities.AuthActivity.class);
                login.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                context.startActivity(login);
            }
        }
    }
}
