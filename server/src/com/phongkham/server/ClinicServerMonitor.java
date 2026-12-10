package com.phongkham.server;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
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
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Theo dõi kết nối TCP theo IP, khóa/mở khóa IP (Lock) và nhật ký lỗi cho giao diện Server Standalone.
 */
final class ClinicServerMonitor {
    private static final int MAX_PACKETS = 500;
    private static final int MAX_ERRORS = 1000;
    private static final int AUTO_LOCK_THRESHOLD = 10;
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(VN_ZONE);
    private static final DateTimeFormatter FULL_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss").withZone(VN_ZONE);

    interface MonitorListener {
        void onMonitorChanged();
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
        volatile String lockedAt = "";

        ClientIpRecord(String ip) {
            this.ip = ip;
        }
    }

    static final class ErrorEntry {
        final String time;
        final String ip;
        final String errorCode;
        final String action;
        final String requestId;
        final String message;

        ErrorEntry(String time, String ip, String errorCode, String action, String requestId, String message) {
            this.time = time;
            this.ip = ip;
            this.errorCode = errorCode;
            this.action = action;
            this.requestId = requestId;
            this.message = message;
        }
    }

    private static final Map<String, ClientIpRecord> CLIENTS = new ConcurrentHashMap<>();
    private static final List<String> PACKET_LOGS = new ArrayList<>();
    private static final List<ErrorEntry> ERROR_LOGS = new ArrayList<>();
    private static final List<MonitorListener> LISTENERS = new CopyOnWriteArrayList<>();

    private static final AtomicInteger ACTIVE_CONNECTIONS = new AtomicInteger();
    private static final AtomicLong TOTAL_CONNECTIONS = new AtomicLong();
    private static final AtomicLong STRING_PACKETS = new AtomicLong();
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

    static String detectLanIps() {
        List<String> ips = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface iface = interfaces.nextElement();
                if (!iface.isUp() || iface.isLoopback() || iface.isVirtual()) continue;
                Enumeration<InetAddress> addrs = iface.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        String host = addr.getHostAddress();
                        if (!ips.contains(host)) ips.add(host);
                    }
                }
            }
        } catch (Exception ignored) {}
        if (ips.isEmpty()) {
            try {
                ips.add(InetAddress.getLocalHost().getHostAddress());
            } catch (Exception ignored) {
                ips.add("127.0.0.1");
            }
        }
        return String.join(", ", ips);
    }

    static Path serverFilesDirectory() {
        Path dbParent = ClinicStore.databasePath().toAbsolutePath().getParent();
        Path dir = (dbParent != null ? dbParent : Path.of(".")).resolve("files");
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
        record.lockedAt = FULL_FMT.format(Instant.now());
        appendPacketLog("[LOCK IP] Đã khóa IP " + record.ip + " — Lý do: " + record.lockReason);
        notifyListeners();
    }

    static void unlockIp(String ip) {
        if (ip == null || ip.isBlank()) return;
        ClientIpRecord record = CLIENTS.get(ip.trim());
        if (record != null) {
            record.locked = false;
            record.lockReason = "";
            record.lockedAt = "";
            record.errorCount.set(0);
            appendPacketLog("[UNLOCK IP] Đã mở khóa IP " + record.ip);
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

    static void onClientConnected(String ip, int port) {
        ClientIpRecord record = recordFor(ip);
        record.lastPort = port;
        record.activeConnections.incrementAndGet();
        record.totalConnections.incrementAndGet();
        record.lastSeen = FULL_FMT.format(Instant.now());
        ACTIVE_CONNECTIONS.incrementAndGet();
        TOTAL_CONNECTIONS.incrementAndGet();
        notifyListeners();
    }

    static void onClientDisconnected(String ip) {
        ClientIpRecord record = CLIENTS.get(ip == null ? "unknown" : ip.trim());
        if (record != null) {
            record.activeConnections.updateAndGet(v -> Math.max(0, v - 1));
        }
        ACTIVE_CONNECTIONS.updateAndGet(v -> Math.max(0, v - 1));
        notifyListeners();
    }

    static void recordStringPacket(String ip, int port, String action, String userLabel,
                                   boolean success, long durationMs, String errorCode,
                                   String requestId, String errorMsg, String summary) {
        ClientIpRecord record = recordFor(ip);
        record.lastPort = port;
        record.stringPackets.incrementAndGet();
        if (userLabel != null && !userLabel.isBlank()) record.lastUser = userLabel;
        if (action != null && !action.isBlank()) record.lastAction = action;
        record.lastSeen = FULL_FMT.format(Instant.now());
        STRING_PACKETS.incrementAndGet();

        String statusText = success ? "OK" : ("ERROR:" + errorCode);
        appendPacketLog(String.format("[%s:%d] [CHUỖI] %-26s -> %-18s (%d ms) %s",
                record.ip, port, action == null ? "-" : action, statusText, durationMs,
                summary == null ? "" : summary));

        if (!success) {
            recordError(record.ip, errorCode, action, requestId, errorMsg);
        } else {
            notifyListeners();
        }
    }

    static void recordFilePacket(String ip, int port, String action, String userLabel,
                                 String fileName, long bytes, boolean success, long durationMs,
                                 String errorCode, String requestId, String errorMsg) {
        ClientIpRecord record = recordFor(ip);
        record.lastPort = port;
        record.filePackets.incrementAndGet();
        if (userLabel != null && !userLabel.isBlank()) record.lastUser = userLabel;
        if (action != null && !action.isBlank()) record.lastAction = action;
        record.lastSeen = FULL_FMT.format(Instant.now());
        FILE_PACKETS.incrementAndGet();

        String statusText = success ? ("FILE " + fileName + " (" + bytes + " bytes)") : ("ERROR:" + errorCode);
        appendPacketLog(String.format("[%s:%d] [FILE ] %-26s -> %s (%d ms)",
                record.ip, port, action == null ? "-" : action, statusText, durationMs));

        if (!success) {
            recordError(record.ip, errorCode, action, requestId, errorMsg);
        } else {
            notifyListeners();
        }
    }

    static void recordError(String ip, String errorCode, String action, String requestId, String message) {
        ClientIpRecord record = recordFor(ip);
        long errs = record.errorCount.incrementAndGet();
        TOTAL_ERRORS.incrementAndGet();

        String nowStr = FULL_FMT.format(Instant.now());
        ErrorEntry entry = new ErrorEntry(
                nowStr,
                record.ip,
                (errorCode == null || errorCode.isBlank()) ? "OTHER" : errorCode,
                (action == null || action.isBlank()) ? "-" : action,
                (requestId == null || requestId.isBlank()) ? "-" : requestId,
                (message == null || message.isBlank()) ? "Không rõ chi tiết lỗi." : message
        );
        synchronized (ERROR_LOGS) {
            ERROR_LOGS.add(0, entry);
            while (ERROR_LOGS.size() > MAX_ERRORS) {
                ERROR_LOGS.remove(ERROR_LOGS.size() - 1);
            }
        }
        if (AUTO_LOCK.get() && !record.locked && !"IP_BLOCKED".equals(entry.errorCode) && errs >= AUTO_LOCK_THRESHOLD) {
            record.locked = true;
            record.lockReason = "Tự động khóa sau " + errs + " lỗi liên tiếp";
            record.lockedAt = nowStr;
            appendPacketLog("[AUTO-LOCK] Đã tự động khóa IP " + record.ip + " (" + errs + " lỗi)");
        }
        notifyListeners();
    }

    static void appendSystemLog(String line) {
        appendPacketLog(line);
        notifyListeners();
    }

    private static void appendPacketLog(String line) {
        String formatted = "[" + TIME_FMT.format(Instant.now()) + "] " + line;
        synchronized (PACKET_LOGS) {
            PACKET_LOGS.add(formatted);
            while (PACKET_LOGS.size() > MAX_PACKETS) {
                PACKET_LOGS.remove(0);
            }
        }
    }

    static List<ClientIpRecord> snapshotClients() {
        List<ClientIpRecord> list = new ArrayList<>(CLIENTS.values());
        list.sort(Comparator.comparing((ClientIpRecord c) -> !c.locked)
                .thenComparing(c -> c.ip));
        return list;
    }

    static List<String> snapshotPackets() {
        synchronized (PACKET_LOGS) {
            return new ArrayList<>(PACKET_LOGS);
        }
    }

    static List<ErrorEntry> snapshotErrors() {
        synchronized (ERROR_LOGS) {
            return new ArrayList<>(ERROR_LOGS);
        }
    }

    static void clearPacketLogs() {
        synchronized (PACKET_LOGS) {
            PACKET_LOGS.clear();
        }
        notifyListeners();
    }

    static void clearErrorLogs() {
        synchronized (ERROR_LOGS) {
            ERROR_LOGS.clear();
        }
        notifyListeners();
    }

    static String exportErrorsToFile(Path target) throws IOException {
        List<ErrorEntry> entries = snapshotErrors();
        StringBuilder sb = new StringBuilder();
        sb.append("=== NHẬT KÝ LỖI SERVER TCP PHÒNG KHÁM LÊ LỢI ===\n");
        sb.append("Thời điểm xuất: ").append(FULL_FMT.format(Instant.now())).append("\n");
        sb.append("Tổng số dòng lỗi: ").append(entries.size()).append("\n\n");
        for (ErrorEntry e : entries) {
            sb.append(String.format("[%s] IP=%s | Code=%s | Action=%s | ReqId=%s | %s%n",
                    e.time, e.ip, e.errorCode, e.action, e.requestId, e.message));
        }
        Files.writeString(target, sb.toString(), StandardCharsets.UTF_8);
        return target.toAbsolutePath().toString();
    }

    static int activeConnections() { return ACTIVE_CONNECTIONS.get(); }
    static long totalConnections() { return TOTAL_CONNECTIONS.get(); }
    static long stringPackets() { return STRING_PACKETS.get(); }
    static long filePackets() { return FILE_PACKETS.get(); }
    static long totalErrors() { return TOTAL_ERRORS.get(); }
    static long lockedIpCount() {
        return CLIENTS.values().stream().filter(c -> c.locked).count();
    }
}
