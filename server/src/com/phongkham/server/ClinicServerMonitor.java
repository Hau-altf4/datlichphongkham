package com.phongkham.server;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Bộ giám sát TCP Socket Server:
 * - Client đang kết nối (từng socket + luồng phục vụ + ngắt kết nối)
 * - Thống kê yêu cầu theo action
 * - Gói tin qua socket (NHẬN / GỬI, chuỗi JSON đã che mật khẩu & truyền file)
 * - Nhật ký hoạt động & Quản lý lỗi (Chưa xem / Đã xử lý, xuất .log/.txt/.json)
 * - Quản lý IP & Lock/Unlock IP
 */
final class ClinicServerMonitor {
    private static final int MAX_PACKETS = 600;
    private static final int MAX_LOGS = 1500;
    private static final int MAX_ERRORS = 1000;
    private static final int AUTO_LOCK_THRESHOLD = 10;
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter PKT_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss.SSS").withZone(VN_ZONE);
    private static final DateTimeFormatter LOG_TIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss.SSS").withZone(VN_ZONE);
    private static final DateTimeFormatter SHORT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss").withZone(VN_ZONE);
    private static final Set<String> SECRET_KEYS = Set.of("password", "currentPassword", "token", "otp", "matKhau");

    interface MonitorListener {
        void onMonitorChanged();
    }

    static final class ActiveSocketSession {
        final long id;
        final Socket socket;
        final String clientIp;
        final String clientEndpoint;
        final String serverEndpoint;
        final String connectedAt;
        final AtomicLong receivedPackets = new AtomicLong();
        volatile String account = "-";
        volatile String role = "-";
        volatile String authToken = "";

        ActiveSocketSession(long id, Socket socket, String clientIp, String clientEndpoint, String serverEndpoint) {
            this.id = id;
            this.socket = socket;
            this.clientIp = clientIp;
            this.clientEndpoint = clientEndpoint;
            this.serverEndpoint = serverEndpoint;
            this.connectedAt = SHORT_FMT.format(Instant.now());
        }
    }

    static final class ClientIpRecord {
        final String ip;
        volatile int lastPort;
        final AtomicInteger activeConnections = new AtomicInteger();
        final AtomicLong totalConnections = new AtomicLong();
        final AtomicLong stringPackets = new AtomicLong();
        final AtomicLong filePackets = new AtomicLong();
        final AtomicLong errorCount = new AtomicLong();
        volatile String lastUser = "Chưa đăng nhập";
        volatile String lastAction = "-";
        volatile String lastSeen = "-";
        volatile boolean locked;
        volatile String lockReason = "";

        ClientIpRecord(String ip) {
            this.ip = ip;
        }
    }

    static final class ActionStat {
        final String action;
        final AtomicLong requests = new AtomicLong();
        final AtomicLong errors = new AtomicLong();
        final AtomicLong totalMs = new AtomicLong();

        ActionStat(String action) {
            this.action = action;
        }
    }

    static final class PacketRecord {
        final String time;
        final String direction; // NHẬN | GỬI
        final String clientEndpoint;
        final String type;      // REQUEST | RESPONSE | FILE
        final String action;
        final long bytes;
        final String payload;

        PacketRecord(String time, String direction, String clientEndpoint, String type, String action, long bytes, String payload) {
            this.time = time;
            this.direction = direction;
            this.clientEndpoint = clientEndpoint;
            this.type = type;
            this.action = action;
            this.bytes = bytes;
            this.payload = payload;
        }
    }

    static final class LogEntry {
        final String time;
        final String level; // INFO | WARN | ERROR
        final String ip;
        final String account;
        final String action;
        final String requestId;
        final String result;
        final String errorCode;
        final String durationMs;
        final String message;

        LogEntry(String time, String level, String ip, String account, String action,
                 String requestId, String result, String errorCode, String durationMs, String message) {
            this.time = time;
            this.level = level;
            this.ip = ip;
            this.account = account;
            this.action = action;
            this.requestId = requestId;
            this.result = result;
            this.errorCode = errorCode;
            this.durationMs = durationMs;
            this.message = message;
        }
    }

    static final class ErrorEntry {
        final long id;
        final String time;
        final String level;
        final String ip;
        final String account;
        final String action;
        final String requestId;
        final String result;
        final String errorCode;
        final String durationMs;
        final String message;
        final String maskedRequest;
        volatile String status; // "Chưa xem" | "Đã xử lý"

        ErrorEntry(long id, String time, String level, String ip, String account, String action,
                   String requestId, String result, String errorCode, String durationMs,
                   String message, String maskedRequest) {
            this.id = id;
            this.time = time;
            this.level = level;
            this.ip = ip;
            this.account = account;
            this.action = action;
            this.requestId = requestId;
            this.result = result;
            this.errorCode = errorCode;
            this.durationMs = durationMs;
            this.message = message;
            this.maskedRequest = maskedRequest;
            this.status = "Chưa xem";
        }
    }

    private static final AtomicLong SOCKET_SEQ = new AtomicLong();
    private static final AtomicLong ERROR_SEQ = new AtomicLong();
    private static final Map<Long, ActiveSocketSession> ACTIVE_SOCKETS = new ConcurrentHashMap<>();
    private static final Map<String, ClientIpRecord> CLIENTS = new ConcurrentHashMap<>();
    private static final Map<String, ActionStat> ACTION_STATS = new ConcurrentHashMap<>();
    private static final List<PacketRecord> PACKETS = new ArrayList<>();
    private static final List<LogEntry> ACTIVITY_LOGS = new ArrayList<>();
    private static final List<ErrorEntry> ERROR_LOGS = new ArrayList<>();
    private static final List<MonitorListener> LISTENERS = new CopyOnWriteArrayList<>();

    private static final AtomicInteger ACTIVE_CONNECTIONS = new AtomicInteger();
    private static final AtomicLong TOTAL_CONNECTIONS = new AtomicLong();
    private static final AtomicLong RECEIVED_PACKETS = new AtomicLong();
    private static final AtomicLong RECEIVED_BYTES = new AtomicLong();
    private static final AtomicLong SENT_PACKETS = new AtomicLong();
    private static final AtomicLong SENT_BYTES = new AtomicLong();
    private static final AtomicLong FILE_PACKETS = new AtomicLong();
    private static final AtomicLong TOTAL_ERRORS = new AtomicLong();
    private static final AtomicBoolean AUTO_LOCK = new AtomicBoolean(false);

    private ClinicServerMonitor() {}

    static void addListener(MonitorListener listener) {
        if (listener != null) LISTENERS.add(listener);
    }

    static void removeListener(MonitorListener listener) {
        LISTENERS.remove(listener);
    }

    private static void notifyListeners() {
        for (MonitorListener listener : LISTENERS) {
            listener.onMonitorChanged();
        }
    }

    static List<String> detectAllIps() {
        List<String> ips = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface iface = interfaces.nextElement();
                if (!iface.isUp()) continue;
                Enumeration<InetAddress> addrs = iface.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address) {
                        String host = addr.getHostAddress();
                        if (!ips.contains(host)) ips.add(host);
                    }
                }
            }
        } catch (Exception ignored) {}
        if (!ips.contains("127.0.0.1")) ips.add("127.0.0.1");
        return ips;
    }

    static String detectLanIps() {
        List<String> ips = detectAllIps();
        return String.join(", ", ips);
    }

    static Path serverFilesDirectory() {
        Path base;
        if (ClinicStore.isPostgres()) {
            base = Files.isDirectory(Path.of("server")) ? Path.of("server") : Path.of(".");
        } else {
            Path dbParent = ClinicStore.databasePath().toAbsolutePath().getParent();
            base = dbParent != null ? dbParent : Path.of(".");
        }
        Path dir = base.toAbsolutePath().resolve("files");
        try {
            Files.createDirectories(dir);
        } catch (IOException ignored) {}
        return dir;
    }

    private static ClientIpRecord recordFor(String ip) {
        String key = (ip == null || ip.isBlank()) ? "unknown" : ip.trim();
        return CLIENTS.computeIfAbsent(key, ClientIpRecord::new);
    }

    static boolean isIpLocked(String ip) {
        if (ip == null || ip.isBlank()) return false;
        ClientIpRecord record = CLIENTS.get(ip.trim());
        return record != null && record.locked;
    }

    static void lockIp(String ip, String reason) {
        if (ip == null || ip.isBlank()) return;
        ClientIpRecord record = recordFor(ip);
        record.locked = true;
        record.lockReason = (reason == null || reason.isBlank()) ? "Khóa thủ công bởi quản trị Server" : reason.trim();
        appendSystemLog("WARN", record.ip, "LOCK_IP", "Đã khóa IP " + record.ip + " — " + record.lockReason);
        for (ActiveSocketSession s : ACTIVE_SOCKETS.values()) {
            if (record.ip.equals(s.clientIp)) {
                try { s.socket.close(); } catch (IOException ignored) {}
            }
        }
        notifyListeners();
    }

    static void unlockIp(String ip) {
        if (ip == null || ip.isBlank()) return;
        ClientIpRecord record = CLIENTS.get(ip.trim());
        if (record != null) {
            record.locked = false;
            record.lockReason = "";
            record.errorCount.set(0);
            appendSystemLog("INFO", record.ip, "UNLOCK_IP", "Đã mở khóa IP " + record.ip);
            notifyListeners();
        }
    }

    static void setAutoLockEnabled(boolean enabled) {
        AUTO_LOCK.set(enabled);
        notifyListeners();
    }

    static boolean isAutoLockEnabled() {
        return AUTO_LOCK.get();
    }

    static ActiveSocketSession onSocketOpened(Socket socket) {
        String clientIp = socket.getInetAddress() != null ? socket.getInetAddress().getHostAddress() : "unknown";
        int remotePort = socket.getPort();
        String clientEndpoint = clientIp + ":" + remotePort;
        String serverIp = socket.getLocalAddress() != null ? socket.getLocalAddress().getHostAddress() : "127.0.0.1";
        String serverEndpoint = serverIp + ":" + socket.getLocalPort();

        long id = SOCKET_SEQ.incrementAndGet();
        ActiveSocketSession session = new ActiveSocketSession(id, socket, clientIp, clientEndpoint, serverEndpoint);
        ACTIVE_SOCKETS.put(id, session);

        ClientIpRecord record = recordFor(clientIp);
        record.lastPort = remotePort;
        record.activeConnections.incrementAndGet();
        record.totalConnections.incrementAndGet();
        record.lastSeen = SHORT_FMT.format(Instant.now());
        ACTIVE_CONNECTIONS.incrementAndGet();
        TOTAL_CONNECTIONS.incrementAndGet();

        appendLog(new LogEntry(LOG_TIME_FMT.format(Instant.now()), "INFO", clientIp, "", "", "", "", "", "",
                "Client kết nối " + clientEndpoint));
        notifyListeners();
        return session;
    }

    static void onSocketClosed(ActiveSocketSession session) {
        if (session == null) return;
        ACTIVE_SOCKETS.remove(session.id);
        ClientIpRecord record = CLIENTS.get(session.clientIp);
        if (record != null) {
            record.activeConnections.updateAndGet(v -> Math.max(0, v - 1));
        }
        ACTIVE_CONNECTIONS.updateAndGet(v -> Math.max(0, v - 1));
        notifyListeners();
    }

    static void disconnectSocket(long sessionId) {
        ActiveSocketSession session = ACTIVE_SOCKETS.get(sessionId);
        if (session != null) {
            ClinicProtocol.revokeSession(session.authToken);
            try {
                session.socket.close();
            } catch (IOException ignored) {}
            appendSystemLog("WARN", session.clientIp, "DISCONNECT",
                    "Quản trị Server đã ngắt kết nối client " + session.clientEndpoint);
        }
    }

    static void updateSessionIdentity(ActiveSocketSession session, String account, String role) {
        if (session == null) return;
        if (account != null && !account.isBlank()) session.account = account;
        if (role != null && !role.isBlank()) session.role = role;
    }

    static void updateSessionToken(ActiveSocketSession session, String token) {
        if (session != null && token != null && !token.isBlank()) session.authToken = token;
    }

    static void recordInboundPacket(ActiveSocketSession session, String action, long bytes, String rawJson) {
        if (session != null) {
            session.receivedPackets.incrementAndGet();
        }
        RECEIVED_PACKETS.incrementAndGet();
        RECEIVED_BYTES.addAndGet(bytes);
        String clientEndpoint = session != null ? session.clientEndpoint : "-";
        addPacket(new PacketRecord(PKT_TIME_FMT.format(Instant.now()), "NHẬN", clientEndpoint, "REQUEST",
                action == null ? "-" : action, bytes, maskJson(rawJson)));
        notifyListeners();
    }

    static void recordOutboundPacket(ActiveSocketSession session, String type, String action, long bytes, String rawPayload) {
        SENT_PACKETS.incrementAndGet();
        SENT_BYTES.addAndGet(bytes);
        if ("FILE".equals(type)) FILE_PACKETS.incrementAndGet();
        String clientEndpoint = session != null ? session.clientEndpoint : "-";
        addPacket(new PacketRecord(PKT_TIME_FMT.format(Instant.now()), "GỬI", clientEndpoint, type,
                action == null ? "-" : action, bytes, maskJson(rawPayload)));
        notifyListeners();
    }

    static void recordActionOutcome(ActiveSocketSession session, String ip, String account, String role,
                                    String action, String requestId, boolean success, long durationMs,
                                    String errorCode, String message, String maskedRequestJson, boolean isFile) {
        String safeAction = (action == null || action.isBlank()) ? "-" : action;
        String safeIp = (ip == null || ip.isBlank()) ? "unknown" : ip;
        ClientIpRecord ipRec = recordFor(safeIp);
        if (isFile) ipRec.filePackets.incrementAndGet();
        else ipRec.stringPackets.incrementAndGet();
        if (account != null && !account.isBlank()) {
            ipRec.lastUser = account + (role != null && !role.isBlank() ? " (" + role + ")" : "");
        }
        ipRec.lastAction = safeAction;
        ipRec.lastSeen = SHORT_FMT.format(Instant.now());

        ActionStat stat = ACTION_STATS.computeIfAbsent(safeAction, ActionStat::new);
        stat.requests.incrementAndGet();
        stat.totalMs.addAndGet(durationMs);
        if (!success) stat.errors.incrementAndGet();

        String level = success ? "INFO" : ("VALIDATION_ERROR".equals(errorCode) || "UNAUTHENTICATED".equals(errorCode)
                || "CONFLICT".equals(errorCode) || "BUSINESS_RULE".equals(errorCode) ? "WARN" : "ERROR");
        String result = success ? "OK" : "ERROR";
        String errCol = success ? "" : (errorCode == null ? "ERROR" : errorCode);

        appendLog(new LogEntry(
                LOG_TIME_FMT.format(Instant.now()),
                level,
                safeIp,
                account == null ? "" : account,
                safeAction,
                requestId == null ? "" : requestId,
                result,
                errCol,
                String.valueOf(durationMs),
                message == null ? "" : message
        ));

        if (!success) {
            recordErrorInternal(level, safeIp, account == null ? "" : account, errCol, safeAction,
                    requestId == null ? "" : requestId, durationMs, message, maskedRequestJson);
        } else {
            notifyListeners();
        }
    }

    static void recordError(String ip, String errorCode, String action, String requestId, String message) {
        String safeIp = (ip == null || ip.isBlank()) ? "unknown" : ip;
        String safeErr = (errorCode == null || errorCode.isBlank()) ? "ERROR" : errorCode;
        String safeAction = (action == null || action.isBlank()) ? "-" : action;
        appendLog(new LogEntry(LOG_TIME_FMT.format(Instant.now()), "ERROR", safeIp, "", safeAction,
                requestId == null ? "" : requestId, "ERROR", safeErr, "", message == null ? "" : message));
        recordErrorInternal("ERROR", safeIp, "", safeErr, safeAction, requestId == null ? "" : requestId, 0, message, "");
    }

    private static void recordErrorInternal(String level, String ip, String account, String errorCode,
                                            String action, String requestId, long durationMs,
                                            String message, String maskedRequestJson) {
        TOTAL_ERRORS.incrementAndGet();
        ClientIpRecord record = recordFor(ip);
        long errCount = record.errorCount.incrementAndGet();
        record.lastAction = action;
        record.lastSeen = SHORT_FMT.format(Instant.now());

        if (AUTO_LOCK.get() && !record.locked && errCount >= AUTO_LOCK_THRESHOLD) {
            record.locked = true;
            record.lockReason = "Tự động khóa do vượt quá " + AUTO_LOCK_THRESHOLD + " lỗi";
            appendSystemLog("WARN", record.ip, "AUTO_LOCK", "Tự động khóa IP " + record.ip);
        }

        ErrorEntry entry = new ErrorEntry(
                ERROR_SEQ.incrementAndGet(),
                LOG_TIME_FMT.format(Instant.now()),
                level,
                record.ip,
                account,
                action,
                requestId,
                "ERROR",
                errorCode,
                String.valueOf(durationMs),
                message == null ? "" : message,
                maskedRequestJson == null ? "" : maskedRequestJson
        );
        synchronized (ERROR_LOGS) {
            ERROR_LOGS.add(0, entry);
            if (ERROR_LOGS.size() > MAX_ERRORS) {
                ERROR_LOGS.remove(ERROR_LOGS.size() - 1);
            }
        }
        notifyListeners();
    }

    static void appendSystemLog(String text) {
        appendSystemLog("INFO", "", "", text);
    }

    static void appendSystemLog(String level, String ip, String action, String text) {
        appendLog(new LogEntry(LOG_TIME_FMT.format(Instant.now()), level, ip, "", action, "", "", "", "", text));
        notifyListeners();
    }

    private static void addPacket(PacketRecord record) {
        synchronized (PACKETS) {
            PACKETS.add(0, record);
            if (PACKETS.size() > MAX_PACKETS) {
                PACKETS.remove(PACKETS.size() - 1);
            }
        }
    }

    private static void appendLog(LogEntry entry) {
        synchronized (ACTIVITY_LOGS) {
            ACTIVITY_LOGS.add(entry);
            if (ACTIVITY_LOGS.size() > MAX_LOGS) {
                ACTIVITY_LOGS.remove(0);
            }
        }
    }

    static void markErrorHandled(long errorId) {
        synchronized (ERROR_LOGS) {
            for (ErrorEntry e : ERROR_LOGS) {
                if (e.id == errorId) {
                    e.status = "Đã xử lý";
                    break;
                }
            }
        }
        notifyListeners();
    }

    static void clearPacketLogs() {
        synchronized (PACKETS) {
            PACKETS.clear();
        }
        notifyListeners();
    }

    static void clearActivityLogs() {
        synchronized (ACTIVITY_LOGS) {
            ACTIVITY_LOGS.clear();
        }
        notifyListeners();
    }

    static void clearErrorLogs() {
        synchronized (ERROR_LOGS) {
            ERROR_LOGS.clear();
        }
        notifyListeners();
    }

    static List<ActiveSocketSession> snapshotActiveSockets() {
        List<ActiveSocketSession> list = new ArrayList<>(ACTIVE_SOCKETS.values());
        list.sort(Comparator.comparingLong(s -> s.id));
        return list;
    }

    static List<ActionStat> snapshotActionStats() {
        List<ActionStat> list = new ArrayList<>(ACTION_STATS.values());
        list.sort((a, b) -> Long.compare(b.requests.get(), a.requests.get()));
        return list;
    }

    static List<PacketRecord> snapshotPackets() {
        synchronized (PACKETS) {
            return new ArrayList<>(PACKETS);
        }
    }

    static List<LogEntry> snapshotActivityLogs() {
        synchronized (ACTIVITY_LOGS) {
            return new ArrayList<>(ACTIVITY_LOGS);
        }
    }

    static List<ClientIpRecord> snapshotClients() {
        List<ClientIpRecord> list = new ArrayList<>(CLIENTS.values());
        list.sort(Comparator.comparing((ClientIpRecord r) -> !r.locked).thenComparing(r -> r.ip));
        return list;
    }

    static List<ErrorEntry> snapshotErrors() {
        synchronized (ERROR_LOGS) {
            return new ArrayList<>(ERROR_LOGS);
        }
    }

    static int activeConnections() { return ACTIVE_SOCKETS.size(); }
    static long totalConnections() { return TOTAL_CONNECTIONS.get(); }
    static long receivedPacketCount() { return RECEIVED_PACKETS.get(); }
    static long receivedBytes() { return RECEIVED_BYTES.get(); }
    static long sentPacketCount() { return SENT_PACKETS.get(); }
    static long sentBytes() { return SENT_BYTES.get(); }
    static long filePackets() { return FILE_PACKETS.get(); }
    static long totalErrors() { return TOTAL_ERRORS.get(); }
    static int lockedIpCount() {
        int count = 0;
        for (ClientIpRecord r : CLIENTS.values()) if (r.locked) count++;
        return count;
    }

    static String maskJson(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        if (!trimmed.startsWith("{")) return trimmed;
        try {
            JSONObject obj = new JSONObject(trimmed);
            maskObject(obj);
            return obj.toString();
        } catch (Exception e) {
            return trimmed;
        }
    }

    private static void maskObject(JSONObject obj) {
        for (String key : new ArrayList<>(obj.keySet())) {
            Object val = obj.opt(key);
            if (SECRET_KEYS.contains(key)) {
                obj.put(key, "***");
            } else if ("contentBase64".equals(key) && val instanceof String) {
                obj.put(key, "<base64:" + ((String) val).length() + " chars>");
            } else if ("fileContent".equals(key) && val instanceof String) {
                obj.put(key, "<file:" + ((String) val).length() + " chars>");
            } else if (val instanceof JSONObject) {
                maskObject((JSONObject) val);
            } else if (val instanceof JSONArray) {
                JSONArray arr = (JSONArray) val;
                for (int i = 0; i < arr.length(); i++) {
                    Object item = arr.opt(i);
                    if (item instanceof JSONObject) maskObject((JSONObject) item);
                }
            }
        }
    }

    static String exportActivityLogs(Path output, String format) throws IOException {
        Files.createDirectories(output.toAbsolutePath().getParent());
        List<LogEntry> list = snapshotActivityLogs();
        if ("json".equalsIgnoreCase(format)) {
            JSONArray arr = new JSONArray();
            for (LogEntry e : list) {
                arr.put(new JSONObject().put("time", e.time).put("level", e.level).put("ip", e.ip)
                        .put("account", e.account).put("action", e.action).put("requestId", e.requestId)
                        .put("result", e.result).put("errorCode", e.errorCode).put("ms", e.durationMs)
                        .put("message", e.message));
            }
            Files.writeString(output, arr.toString(2), StandardCharsets.UTF_8);
        } else {
            StringBuilder sb = new StringBuilder();
            for (LogEntry e : list) {
                sb.append(String.format("%s | %-5s | %-15s | %-22s | %-24s | %-6s | %-14s | %4sms | %s%n",
                        e.time, e.level, e.ip, e.account, e.action, e.result, e.errorCode, e.durationMs, e.message));
            }
            Files.writeString(output, sb.toString(), StandardCharsets.UTF_8);
        }
        return output.toAbsolutePath().toString();
    }

    static String exportErrors(Path output, String format) throws IOException {
        Files.createDirectories(output.toAbsolutePath().getParent());
        List<ErrorEntry> list = snapshotErrors();
        if ("json".equalsIgnoreCase(format)) {
            JSONArray arr = new JSONArray();
            for (ErrorEntry e : list) {
                arr.put(new JSONObject().put("time", e.time).put("level", e.level).put("ip", e.ip)
                        .put("account", e.account).put("action", e.action).put("requestId", e.requestId)
                        .put("errorCode", e.errorCode).put("ms", e.durationMs).put("status", e.status)
                        .put("message", e.message).put("request", e.maskedRequest));
            }
            Files.writeString(output, arr.toString(2), StandardCharsets.UTF_8);
        } else {
            StringBuilder sb = new StringBuilder();
            for (ErrorEntry e : list) {
                sb.append(String.format("%s | %-5s | %-15s | %-20s | %-24s | %-16s | %-10s | %s%n",
                        e.time, e.level, e.ip, e.account, e.action, e.errorCode, e.status, e.message));
            }
            Files.writeString(output, sb.toString(), StandardCharsets.UTF_8);
        }
        return output.toAbsolutePath().toString();
    }

    static Map<String, Integer> errorCountsByCode() {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (ErrorEntry e : snapshotErrors()) {
            map.merge(e.errorCode, 1, Integer::sum);
        }
        return map;
    }

    static Map<String, Integer> errorCountsByAction() {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (ErrorEntry e : snapshotErrors()) {
            map.merge(e.action, 1, Integer::sum);
        }
        return map;
    }
}
