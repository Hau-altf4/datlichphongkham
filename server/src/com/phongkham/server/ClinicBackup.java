package com.phongkham.server;

import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Base64;

final class ClinicBackup {
    private static final byte[] FORMAT = {'C', 'L', 'I', 'N', 'I', 'C', 1};
    private static final int NONCE_LENGTH = 12;

    private ClinicBackup() {}

    static void run(String[] arguments) throws Exception {
        if (arguments.length == 2 && "backup".equals(arguments[0])) {
            backup(ClinicStore.databasePath(), Path.of(arguments[1]), configuredKey());
        } else if (arguments.length == 3 && "restore".equals(arguments[0])) {
            restore(Path.of(arguments[1]), Path.of(arguments[2]), configuredKey());
        } else {
            throw new IllegalArgumentException("Cú pháp: backup <tệp-mã-hóa> hoặc restore <tệp-mã-hóa> <CSDL-mới>.");
        }
    }

    private static SecretKeySpec configuredKey() {
        String raw = System.getenv("CLINIC_BACKUP_KEY");
        if (raw == null) throw new IllegalArgumentException("Thiếu CLINIC_BACKUP_KEY.");
        byte[] key = Base64.getDecoder().decode(raw);
        if (key.length != 32) throw new IllegalArgumentException("Khóa sao lưu cần 32 byte ở dạng Base64.");
        return new SecretKeySpec(key, "AES");
    }

    static void backup(Path source, Path output, SecretKeySpec key) throws IOException, SQLException, GeneralSecurityException {
        if (!Files.isRegularFile(source)) throw new IOException("Không tìm thấy CSDL cần sao lưu.");
        Path destination = output.toAbsolutePath();
        Path partial = Files.createTempFile(destination.getParent(), ".clinic-backup-", ".partial");
        Path directory = Files.createTempDirectory(source.toAbsolutePath().getParent(), ".clinic-snapshot-");
        Path snapshot = directory.resolve("snapshot.db");
        try {
            try (var connection = DriverManager.getConnection("jdbc:sqlite:" + source.toAbsolutePath());
                 var statement = connection.prepareStatement("VACUUM INTO ?")) {
                statement.setString(1, snapshot.toString());
                statement.executeUpdate();
            }
            verify(snapshot);
            byte[] nonce = new byte[NONCE_LENGTH];
            new SecureRandom().nextBytes(nonce);
            try (var target = Files.newOutputStream(partial)) {
                target.write(FORMAT);
                target.write(nonce);
                try (var encrypted = new CipherOutputStream(target, cipher(Cipher.ENCRYPT_MODE, key, nonce))) {
                    Files.copy(snapshot, encrypted);
                }
            }
            Files.move(partial, destination);
        } finally {
            Files.deleteIfExists(snapshot);
            Files.deleteIfExists(directory);
            Files.deleteIfExists(partial);
        }
    }

    static void restore(Path backup, Path output, SecretKeySpec key) throws IOException, SQLException, GeneralSecurityException {
        Path destination = output.toAbsolutePath();
        Path partial = Files.createTempFile(destination.getParent(), ".clinic-restore-", ".partial");
        try {
            try (var input = Files.newInputStream(backup)) {
                if (!Arrays.equals(input.readNBytes(FORMAT.length), FORMAT)) throw new IOException("Định dạng sao lưu không hợp lệ.");
                byte[] nonce = input.readNBytes(NONCE_LENGTH);
                if (nonce.length != NONCE_LENGTH) throw new IOException("Bản sao lưu bị thiếu dữ liệu.");
                try (var decrypted = new CipherInputStream(input, cipher(Cipher.DECRYPT_MODE, key, nonce));
                     var target = Files.newOutputStream(partial)) {
                    decrypted.transferTo(target);
                }
            }
            verify(partial);
            Files.move(partial, destination);
        } finally {
            Files.deleteIfExists(partial);
        }
    }

    private static Cipher cipher(int mode, SecretKeySpec key, byte[] nonce) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key, new GCMParameterSpec(128, nonce));
        cipher.updateAAD(FORMAT);
        return cipher;
    }

    static void verify(Path database) throws SQLException {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database.toAbsolutePath());
             var statement = connection.createStatement()) {
            try (var rows = statement.executeQuery("PRAGMA integrity_check")) {
                if (!rows.next() || !"ok".equals(rows.getString(1))) throw new SQLException("Không đạt kiểm tra toàn vẹn SQLite.");
            }
            try (var rows = statement.executeQuery("PRAGMA foreign_key_check")) {
                if (rows.next()) throw new SQLException("Bản phục hồi có khóa ngoại không hợp lệ.");
            }
            try (var rows = statement.executeQuery("""
                    SELECT COUNT(*) FROM invoices i
                    WHERE i.amount <> coalesce((SELECT SUM(line_total) FROM invoice_items WHERE invoice_id=i.appointment_id),0)
                       OR (json_extract(i.payload,'$.status')='PAID' AND i.amount <>
                           (coalesce((SELECT SUM(p.amount) FROM payments p WHERE p.appointment_id=i.appointment_id),0)
                            - coalesce((SELECT SUM(adj.amount) FROM payment_adjustments adj JOIN payments p
                                ON p.payment_id=adj.payment_id WHERE p.appointment_id=i.appointment_id AND adj.status='APPLIED'),0)))
                    """)) {
                if (!rows.next() || rows.getInt(1) != 0) throw new SQLException("Bản phục hồi có hóa đơn không đối soát được.");
            }
            try (var rows = statement.executeQuery("""
                    SELECT COUNT(*) FROM payrolls p WHERE json_extract(p.payload,'$.total') <>
                       coalesce((SELECT SUM(amount) FROM payroll_items WHERE payroll_id=p.id),0)
                       + coalesce((SELECT SUM(amount) FROM support_payroll_items WHERE payroll_id=p.id),0)
                       + coalesce(json_extract(p.payload,'$.adjustment'),0)
                    """)) {
                if (!rows.next() || rows.getInt(1) != 0) throw new SQLException("Bản phục hồi có lương không đối soát được.");
            }
        }
    }
}
