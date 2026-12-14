package com.phongkham.desktop.config;

public final class ClientConfig {
    private static volatile String host = firstNonBlank(
            System.getProperty("clinicHost"),
            System.getenv("CLINIC_HOST"),
            "127.0.0.1"
    );
    private static volatile int port = parsePort(firstNonBlank(
            System.getProperty("clinicPort"),
            System.getenv("CLINIC_PORT"),
            "8888"
    ));
    private static volatile boolean tls = Boolean.parseBoolean(firstNonBlank(
            System.getProperty("clinicTls"),
            System.getenv("CLINIC_TLS"),
            "false"
    ));

    private ClientConfig() {}

    public static String getHost() {
        return host;
    }

    public static int getPort() {
        return port;
    }

    public static boolean isTls() {
        return tls;
    }

    public static void configure(String newHost, int newPort, boolean useTls) {
        if (newHost != null && !newHost.trim().isEmpty()) {
            host = newHost.trim();
        }
        if (newPort > 0 && newPort <= 65535) {
            port = newPort;
        }
        tls = useTls;
    }

    private static String firstNonBlank(String a, String b, String fallback) {
        if (a != null && !a.trim().isEmpty()) return a.trim();
        if (b != null && !b.trim().isEmpty()) return b.trim();
        return fallback;
    }

    private static int parsePort(String raw) {
        try {
            int parsed = Integer.parseInt(raw);
            return (parsed > 0 && parsed <= 65535) ? parsed : 8888;
        } catch (NumberFormatException e) {
            return 8888;
        }
    }
}
