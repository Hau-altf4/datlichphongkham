package com.phongkham.server;

import org.json.JSONObject;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

final class ClinicStore {
    private static final int SCHEMA_VERSION = 5;
    private static final Path DATABASE = Path.of(
            System.getProperty("clinic.db", System.getenv().getOrDefault("CLINIC_DB", "clinic.db"))).toAbsolutePath();
    private static final String URL = "jdbc:sqlite:" + DATABASE;
    private static final List<String> SCHEMA = List.of(
            "CREATE TABLE IF NOT EXISTS roles (code TEXT PRIMARY KEY)",
            "CREATE TABLE IF NOT EXISTS role_permissions (role TEXT NOT NULL REFERENCES roles, action TEXT NOT NULL, access TEXT NOT NULL CHECK(access IN ('0','V','P','T')), PRIMARY KEY(role,action))",
            "CREATE TABLE IF NOT EXISTS accounts (id INTEGER PRIMARY KEY, email TEXT COLLATE NOCASE UNIQUE, phone TEXT NOT NULL UNIQUE, role TEXT NOT NULL REFERENCES roles, payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS patient_profiles (id INTEGER PRIMARY KEY, account_id INTEGER UNIQUE REFERENCES accounts, phone TEXT NOT NULL UNIQUE, payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS specialties (id INTEGER PRIMARY KEY, payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS doctors (id INTEGER PRIMARY KEY, account_id INTEGER NOT NULL UNIQUE REFERENCES accounts, specialty_id INTEGER NOT NULL REFERENCES specialties, payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS availability (doctor_id INTEGER NOT NULL REFERENCES doctors, date TEXT NOT NULL, shift TEXT NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(doctor_id,date,shift))",
            "CREATE TABLE IF NOT EXISTS shift_assignments (id INTEGER PRIMARY KEY, doctor_id INTEGER NOT NULL REFERENCES doctors, date TEXT NOT NULL, shift TEXT NOT NULL, room TEXT NOT NULL, payload TEXT NOT NULL, UNIQUE(doctor_id,date,shift), UNIQUE(room,date,shift))",
            "CREATE TABLE IF NOT EXISTS appointments (id INTEGER PRIMARY KEY, code TEXT NOT NULL UNIQUE, patient_id INTEGER NOT NULL REFERENCES patient_profiles, doctor_id INTEGER NOT NULL REFERENCES doctors, date TEXT NOT NULL, slot TEXT NOT NULL, status TEXT NOT NULL, queue_number INTEGER NOT NULL, payload TEXT NOT NULL)",
            "CREATE UNIQUE INDEX IF NOT EXISTS uq_patient_slot ON appointments(patient_id, date, slot) WHERE status NOT IN ('CANCELLED', 'NOSHOW')",
            "CREATE UNIQUE INDEX IF NOT EXISTS uq_daily_queue ON appointments(date, queue_number) WHERE queue_number > 0",
            "CREATE INDEX IF NOT EXISTS ix_doctor_slots ON appointments(doctor_id, date, slot)",
            "CREATE TABLE IF NOT EXISTS medical_records (appointment_id INTEGER PRIMARY KEY REFERENCES appointments, payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS invoices (appointment_id INTEGER PRIMARY KEY REFERENCES appointments, amount INTEGER NOT NULL CHECK(amount >= 0), payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS payments (appointment_id INTEGER PRIMARY KEY REFERENCES invoices, amount INTEGER NOT NULL CHECK(amount >= 0), payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS follow_up_plans (id INTEGER PRIMARY KEY, origin_appointment_id INTEGER NOT NULL UNIQUE REFERENCES appointments, patient_id INTEGER NOT NULL REFERENCES patient_profiles, payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS service_orders (id INTEGER PRIMARY KEY, appointment_id INTEGER NOT NULL REFERENCES appointments, service_id INTEGER NOT NULL, payload TEXT NOT NULL, UNIQUE(appointment_id,service_id))",
            "CREATE TABLE IF NOT EXISTS handovers (id INTEGER PRIMARY KEY, date TEXT NOT NULL UNIQUE, payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS referrals (appointment_id INTEGER PRIMARY KEY REFERENCES appointments, payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS notifications (id INTEGER PRIMARY KEY, account_id INTEGER NOT NULL REFERENCES accounts, payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS employees (id INTEGER PRIMARY KEY, account_id INTEGER UNIQUE REFERENCES accounts, phone TEXT NOT NULL UNIQUE, payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS assets (id INTEGER PRIMARY KEY, room TEXT NOT NULL, payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS supply_proposals (id INTEGER PRIMARY KEY, asset_id INTEGER NOT NULL REFERENCES assets, author INTEGER NOT NULL REFERENCES accounts, payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS payrolls (id INTEGER PRIMARY KEY, employee_id INTEGER NOT NULL REFERENCES employees, payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS payroll_items (assignment_id INTEGER PRIMARY KEY REFERENCES shift_assignments, payroll_id INTEGER NOT NULL REFERENCES payrolls, amount INTEGER NOT NULL CHECK(amount > 0), payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS audit_logs (id INTEGER PRIMARY KEY, payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS processed_requests (account_id INTEGER NOT NULL REFERENCES accounts, request_id TEXT NOT NULL, action TEXT NOT NULL, PRIMARY KEY(account_id, request_id))"
    );

    private ClinicStore() {}

    static {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException ignored) {}
    }

    static boolean isPostgres() {
        String sqliteProp = System.getProperty("clinic.db");
        if (sqliteProp != null && !sqliteProp.isBlank()) return false;
        String mode = System.getenv("CLINIC_DB_MODE");
        if ("sqlite".equalsIgnoreCase(mode)) return false;
        if ("postgres".equalsIgnoreCase(mode)) return true;
        String envDb = System.getenv("CLINIC_DB");
        if (envDb != null && !envDb.isBlank() && System.getenv("CLINIC_DB_URL") == null) return false;
        return true;
    }

    static String displayDatabaseUrl() {
        return isPostgres() ? ClinicPostgresStore.jdbcUrl() : URL;
    }

    static Path databasePath() { return DATABASE; }

    private static Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(URL);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys=ON");
            statement.execute("PRAGMA busy_timeout=5000");
            return connection;
        } catch (SQLException e) {
            connection.close();
            throw e;
        }
    }

    static void initialize() {
        if (isPostgres()) {
            ClinicPostgresStore.initialize();
            return;
        }
        try (Connection connection = open(); Statement statement = connection.createStatement()) {
            int version;
            try (ResultSet versions = statement.executeQuery("PRAGMA user_version")) {
                version = versions.next() ? versions.getInt(1) : 0;
            }
            if (version > SCHEMA_VERSION) throw new IllegalStateException("Phiên bản cơ sở dữ liệu chưa được hỗ trợ.");
            if (version == SCHEMA_VERSION) {
                connection.setAutoCommit(false);
                syncPermissions(connection);
                connection.commit();
                return;
            }
            statement.execute("PRAGMA foreign_keys=OFF");
            connection.setAutoCommit(false);
            if (version == 0) {
                for (String sql : SCHEMA) statement.executeUpdate(sql);
            }
            if (version < 2) ClinicSchemaV2.migrate(statement);
            if (version < 3) ClinicSchemaV3.migrate(statement);
            if (version < 4) ClinicSchemaV4.migrate(statement);
            ClinicSchemaV5.migrate(statement);
            syncPermissions(connection);
            try (ResultSet violations = statement.executeQuery("PRAGMA foreign_key_check")) {
                if (violations.next()) throw new SQLException("Khóa ngoại không hợp lệ sau nâng cấp.");
            }
            statement.execute("PRAGMA user_version=" + SCHEMA_VERSION);
            connection.commit();
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể khởi tạo cơ sở dữ liệu phòng khám.", e);
        }
    }

    private static void syncPermissions(Connection connection) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement("INSERT OR IGNORE INTO roles(code) VALUES (?)")) {
            for (String role : ClinicPermissions.ROLES) {
                insert.setString(1, role);
                insert.addBatch();
            }
            insert.executeBatch();
        }
        try (PreparedStatement permissions = connection.prepareStatement(
                     "INSERT OR IGNORE INTO permissions(permission_code,permission_name,object_name) VALUES (?,?,?)");
             PreparedStatement grants = connection.prepareStatement(
                     "INSERT OR IGNORE INTO role_permissions VALUES (?,?,?)")) {
            for (String action : ClinicPermissions.RULES.keySet()) {
                permissions.setString(1, action);
                permissions.setString(2, action.replace('_', ' '));
                permissions.setString(3, action.split("_", 2)[0]);
                permissions.addBatch();
                for (String role : ClinicPermissions.ROLES) {
                    grants.setString(1, role);
                    grants.setString(2, action);
                    grants.setString(3, ClinicPermissions.get(role, action).code);
                    grants.addBatch();
                }
            }
            permissions.executeBatch();
            grants.executeBatch();
        }
        try (PreparedStatement adminUpdate = connection.prepareStatement(
                "INSERT INTO role_permissions(role,action,access) VALUES ('ADMIN',?,?) ON CONFLICT(role,action) DO UPDATE SET access=excluded.access")) {
            for (String action : List.of("GET_AUDIT_LOGS", "ROOM_LIST", "ROOM_SAVE")) {
                adminUpdate.setString(1, action);
                adminUpdate.setString(2, ClinicPermissions.get("ADMIN", action).code);
                adminUpdate.addBatch();
            }
            adminUpdate.executeBatch();
        }
    }

    static void load(List<JSONObject> accounts, List<JSONObject> patients, List<JSONObject> specialties, List<JSONObject> doctors,
                     List<JSONObject> appointments, List<JSONObject> records, List<JSONObject> invoices, List<JSONObject> payments, List<JSONObject> audit) {
        if (isPostgres()) {
            ClinicPostgresStore.load(accounts, patients, specialties, doctors, appointments, records, invoices, payments, audit);
            return;
        }
        try (Connection connection = open()) {
            loadRows(connection, "SELECT json_object('code',code,'value',value) FROM clinic_settings", ServerDatabase.settings);
            loadRows(connection, "SELECT payload FROM accounts ORDER BY id", accounts);
            loadRows(connection, "SELECT payload FROM patients ORDER BY id", patients);
            loadRows(connection, "SELECT payload FROM specialties ORDER BY id", specialties);
            loadRows(connection, "SELECT payload FROM doctor_profiles ORDER BY id", doctors);
            loadRows(connection, "SELECT payload FROM doctor_availability", ClinicSchedule.availability);
            loadRows(connection, "SELECT payload FROM shift_assignments ORDER BY id", ClinicSchedule.assignments);
            loadRows(connection, "SELECT payload FROM appointments ORDER BY id", appointments);
            loadRows(connection, "SELECT payload FROM medical_records ORDER BY appointment_id", records);
            loadRows(connection, "SELECT payload FROM invoices ORDER BY appointment_id", invoices);
            loadRows(connection, "SELECT payload FROM payments ORDER BY payment_id", payments);
            loadRows(connection, "SELECT payload FROM payment_adjustments ORDER BY id", ServerDatabase.paymentAdjustments);
            loadRows(connection, "SELECT payload FROM visit_amendments ORDER BY id", ServerDatabase.visitAmendments);
            loadRows(connection, "SELECT payload FROM follow_up_contacts ORDER BY id", ServerDatabase.followUpContacts);
            loadRows(connection, "SELECT payload FROM follow_up_plans ORDER BY id", ServerDatabase.followUps);
            loadRows(connection, "SELECT payload FROM service_orders ORDER BY id", ServerDatabase.serviceOrders);
            loadRows(connection, "SELECT payload FROM handovers ORDER BY id", ServerDatabase.handovers);
            loadRows(connection, "SELECT payload FROM referrals", ServerDatabase.referrals);
            loadRows(connection, "SELECT payload FROM notifications ORDER BY id DESC", ServerDatabase.notifications);
            loadRows(connection, "SELECT payload FROM employees ORDER BY id", ClinicOperations.employees);
            loadRows(connection, "SELECT payload FROM assets ORDER BY id", ClinicOperations.assets);
            loadRows(connection, "SELECT payload FROM supply_proposals ORDER BY id", ClinicOperations.proposals);
            loadRows(connection, "SELECT payload FROM payrolls ORDER BY id", ClinicOperations.payroll);
            loadRows(connection, "SELECT payload FROM payroll_items ORDER BY assignment_id", ClinicOperations.payrollItems);
            loadRows(connection, "SELECT payload FROM support_availability ORDER BY employee_id,date", ClinicStaffing.availability);
            loadRows(connection, "SELECT payload FROM shift_support ORDER BY id", ClinicStaffing.assignments);
            loadRows(connection, "SELECT payload FROM support_payroll_items ORDER BY support_id", ClinicOperations.supportPayrollItems);
            loadRows(connection, "SELECT payload FROM audit_logs ORDER BY id DESC", audit);
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể đọc cơ sở dữ liệu phòng khám.", e);
        }
    }

    private static void loadRows(Connection connection, String sql, List<JSONObject> rows) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet data = statement.executeQuery(sql)) {
            rows.clear();
            while (data.next()) rows.add(new JSONObject(data.getString(1)));
        }
    }

    static org.json.JSONArray catalog() {
        if (isPostgres()) return ClinicPostgresStore.catalog();
        return jsonList("""
                SELECT json_object('id',service_id,'code',service_code,'name',name,'type',service_type,
                    'bodyRegion',body_region,'fee',price,'specialtyId',coalesce(specialty_id,0),
                    'inHouse',in_house,'active',is_active) FROM services ORDER BY service_id
                """);
    }

    static org.json.JSONArray rooms() {
        if (isPostgres()) return ClinicPostgresStore.rooms();
        return jsonList("""
                SELECT json_object('id',room_id,'code',room_code,'name',room_name,'type',room_type,
                    'status',status,'capacity',capacity) FROM rooms ORDER BY room_code
                """);
    }

    private static org.json.JSONArray jsonList(String sql) {
        try (Connection connection = open(); Statement query = connection.createStatement(); ResultSet rows = query.executeQuery(sql)) {
            org.json.JSONArray results = new org.json.JSONArray();
            while (rows.next()) results.put(new JSONObject(rows.getString(1)));
            return results;
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể đọc danh mục.", e);
        }
    }

    static org.json.JSONArray services(int specialty, String type) {
        if (isPostgres()) return ClinicPostgresStore.services(specialty, type);
        try (Connection connection = open();
             PreparedStatement query = connection.prepareStatement("""
                     SELECT service_id,service_code,name,body_region,price,in_house
                     FROM services WHERE is_active=1 AND service_type=? AND (specialty_id IS NULL OR specialty_id=?)
                     ORDER BY service_id
                     """)) {
            query.setString(1, type);
            query.setInt(2, specialty);
            org.json.JSONArray result = new org.json.JSONArray();
            try (ResultSet rows = query.executeQuery()) {
                while (rows.next()) {
                    result.put(new JSONObject().put("id", rows.getInt("service_id")).put("code", rows.getString("service_code"))
                            .put("name", rows.getString("name")).put("bodyRegion", rows.getString("body_region"))
                            .put("fee", rows.getLong("price")).put("inHouse", rows.getInt("in_house") == 1));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể đọc danh mục dịch vụ.", e);
        }
    }

    static int roomCapacity(String room) {
        if (isPostgres()) return ClinicPostgresStore.roomCapacity(room);
        try (Connection connection = open();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT capacity FROM rooms WHERE room_code=? AND status='ACTIVE'")) {
            query.setString(1, room);
            try (ResultSet rows = query.executeQuery()) {
                return rows.next() ? rows.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể đọc sức chứa phòng.", e);
        }
    }

    static org.json.JSONArray invoiceItems(int visitId) {
        if (isPostgres()) return ClinicPostgresStore.invoiceItems(visitId);
        try (Connection connection = open();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT description,quantity,unit_price,line_total FROM invoice_items WHERE invoice_id=? ORDER BY invoice_item_id")) {
            query.setInt(1, visitId);
            org.json.JSONArray result = new org.json.JSONArray();
            try (ResultSet rows = query.executeQuery()) {
                while (rows.next()) result.put(new JSONObject().put("description", rows.getString("description"))
                        .put("quantity", rows.getInt("quantity")).put("unitPrice", rows.getLong("unit_price"))
                        .put("lineTotal", rows.getLong("line_total")));
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể đọc dòng hóa đơn.", e);
        }
    }

    static boolean deleteRoomByCode(String code) {
        if (isPostgres()) return ClinicPostgresStore.deleteRoomByCode(code);
        try (Connection connection = open();
             PreparedStatement check = connection.prepareStatement("SELECT 1 FROM shift_assignments WHERE room=? LIMIT 1");
             PreparedStatement del = connection.prepareStatement("DELETE FROM rooms WHERE room_code=?")) {
            check.setString(1, code);
            try (ResultSet rs = check.executeQuery()) {
                if (rs.next()) return false;
            }
            del.setString(1, code);
            return del.executeUpdate() > 0;
        } catch (SQLException e) {
            return false;
        }
    }

    static boolean deleteShiftById(int id) {
        if (isPostgres()) return ClinicPostgresStore.deleteShiftById(id);
        try (Connection connection = open();
             PreparedStatement check = connection.prepareStatement("SELECT 1 FROM appointments WHERE assignment_id=? LIMIT 1");
             PreparedStatement del = connection.prepareStatement("DELETE FROM shift_assignments WHERE id=?")) {
            check.setInt(1, id);
            try (ResultSet rs = check.executeQuery()) {
                if (rs.next()) return false;
            }
            del.setInt(1, id);
            return del.executeUpdate() > 0;
        } catch (SQLException e) {
            return false;
        }
    }

    static boolean deleteDoctorById(int id) {
        if (isPostgres()) return ClinicPostgresStore.deleteDoctorById(id);
        try (Connection connection = open();
             PreparedStatement checkAppt = connection.prepareStatement("SELECT 1 FROM appointments WHERE doctor_id=? LIMIT 1");
             PreparedStatement checkShift = connection.prepareStatement("SELECT 1 FROM shift_assignments WHERE doctor_id=? LIMIT 1");
             PreparedStatement del = connection.prepareStatement("DELETE FROM doctor_profiles WHERE id=?")) {
            checkAppt.setInt(1, id);
            try (ResultSet rs = checkAppt.executeQuery()) {
                if (rs.next()) return false;
            }
            checkShift.setInt(1, id);
            try (ResultSet rs = checkShift.executeQuery()) {
                if (rs.next()) return false;
            }
            del.setInt(1, id);
            return del.executeUpdate() > 0;
        } catch (SQLException e) {
            return false;
        }
    }

    static boolean hasPermission(String role, String action) {
        if (isPostgres()) return ClinicPostgresStore.hasPermission(role, action);
        try (Connection connection = open();
             PreparedStatement query = connection.prepareStatement("SELECT access FROM role_permissions WHERE role=? AND action=?")) {
            query.setString(1, role);
            query.setString(2, action);
            try (ResultSet rows = query.executeQuery()) {
                return rows.next() && !"0".equals(rows.getString(1));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể đọc quyền của vai trò.", e);
        }
    }

    static String processedAction(int accountId, String requestId) {
        if (isPostgres()) return ClinicPostgresStore.processedAction(accountId, requestId);
        try (Connection connection = open();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT action FROM processed_requests WHERE account_id=? AND request_id=?")) {
            query.setInt(1, accountId);
            query.setString(2, requestId);
            try (ResultSet rows = query.executeQuery()) {
                return rows.next() ? rows.getString(1) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể kiểm tra mã yêu cầu.", e);
        }
    }

    static void save(List<JSONObject> accounts, List<JSONObject> patients, List<JSONObject> specialties, List<JSONObject> doctors,
                     List<JSONObject> appointments, List<JSONObject> records, List<JSONObject> invoices, List<JSONObject> payments, List<JSONObject> audit,
                     int accountId, String requestId, String action) {
        if (isPostgres()) {
            ClinicPostgresStore.save(accounts, patients, specialties, doctors, appointments, records, invoices, payments, audit, accountId, requestId, action);
            return;
        }
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try {
                saveRows(connection, "INSERT INTO accounts VALUES (?,?,?,?,?) ON CONFLICT(id) DO UPDATE SET email=excluded.email,phone=excluded.phone,role=excluded.role,payload=excluded.payload",
                        accounts, "id", "email", "phone", "role");
                saveRows(connection, "INSERT INTO patients(id,account_id,phone,payload) VALUES (?,?,?,?) ON CONFLICT(id) DO UPDATE SET account_id=excluded.account_id,phone=excluded.phone,payload=excluded.payload",
                        patients, "id", "accountId", "phone");
                saveRows(connection, "INSERT INTO specialties VALUES (?,?) ON CONFLICT(id) DO NOTHING",
                        specialties, "id");
                saveRows(connection, "INSERT INTO doctor_profiles VALUES (?,?,?,?) ON CONFLICT(id) DO UPDATE SET account_id=excluded.account_id,specialty_id=excluded.specialty_id,payload=excluded.payload",
                        doctors, "id", "userId", "specialtyId");
                saveRows(connection, "INSERT INTO doctor_availability VALUES (?,?,?,?) ON CONFLICT(doctor_id,date,shift) DO UPDATE SET payload=excluded.payload",
                        ClinicSchedule.availability, "doctorId", "date", "shift");
                saveRows(connection, "INSERT INTO shift_assignments(id,doctor_id,date,shift,room,payload) VALUES (?,?,?,?,?,?) ON CONFLICT(id) DO UPDATE SET doctor_id=excluded.doctor_id,payload=excluded.payload",
                        ClinicSchedule.assignments, "id", "doctorId", "date", "shift", "room");
                saveRows(connection, """
                        INSERT INTO appointments(id,code,patient_id,doctor_id,date,slot,status,queue_number,service_id,assignment_id,created_by,payload)
                        VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
                        ON CONFLICT(id) DO UPDATE SET doctor_id=excluded.doctor_id,date=excluded.date,
                            slot=excluded.slot,status=excluded.status,queue_number=excluded.queue_number,
                            service_id=excluded.service_id,assignment_id=excluded.assignment_id,payload=excluded.payload
                        """, appointments, "id", "appointmentCode", "patientId", "doctorId", "appointmentDate",
                        "timeSlot", "status", "queueNumber", "serviceId", "assignmentId", "createdBy");
                saveRows(connection, "INSERT INTO medical_records VALUES (?,?) ON CONFLICT(appointment_id) DO NOTHING",
                        records, "appointmentId");
                saveRows(connection, "INSERT INTO invoices VALUES (?,?,?) ON CONFLICT(appointment_id) DO UPDATE SET payload=excluded.payload",
                        invoices, "appointmentId", "total");
                saveRows(connection, "INSERT INTO payments(payment_id,appointment_id,payment_code,reference,amount,payload) VALUES (?,?,?,?,?,?) ON CONFLICT(payment_id) DO NOTHING",
                        payments, "id", "appointmentId", "paymentCode", "reference", "amount");
                saveRows(connection, "INSERT INTO follow_up_plans VALUES (?,?,?,?) ON CONFLICT(id) DO UPDATE SET payload=excluded.payload",
                        ServerDatabase.followUps, "id", "originAppointmentId", "patientId");
                saveRows(connection, "INSERT INTO payment_adjustments VALUES (?,?,?,?,?,?) ON CONFLICT(id) DO UPDATE SET status=excluded.status,payload=excluded.payload",
                        ServerDatabase.paymentAdjustments, "id", "paymentId", "requestedBy", "amount", "status");
                saveRows(connection, "INSERT INTO visit_amendments VALUES (?,?,?,?) ON CONFLICT(id) DO NOTHING",
                        ServerDatabase.visitAmendments, "id", "appointmentId", "doctorId");
                saveRows(connection, "INSERT INTO follow_up_contacts VALUES (?,?,?,?) ON CONFLICT(id) DO NOTHING",
                        ServerDatabase.followUpContacts, "id", "planId", "accountId");
                saveRows(connection, "INSERT INTO service_orders(id,appointment_id,service_id,payload) VALUES (?,?,?,?) ON CONFLICT(id) DO UPDATE SET payload=excluded.payload",
                        ServerDatabase.serviceOrders, "id", "appointmentId", "serviceId");
                saveRows(connection, "INSERT INTO handovers VALUES (?,?,?) ON CONFLICT(id) DO UPDATE SET payload=excluded.payload",
                        ServerDatabase.handovers, "id", "date");
                saveRows(connection, "INSERT INTO referrals VALUES (?,?) ON CONFLICT(appointment_id) DO NOTHING",
                        ServerDatabase.referrals, "appointmentId");
                saveRows(connection, "INSERT INTO notifications VALUES (?,?,?) ON CONFLICT(id) DO UPDATE SET payload=excluded.payload",
                        ServerDatabase.notifications, "id", "accountId");
                saveRows(connection, "INSERT INTO employees VALUES (?,?,?,?) ON CONFLICT(id) DO UPDATE SET account_id=excluded.account_id,phone=excluded.phone,payload=excluded.payload",
                        ClinicOperations.employees, "id", "accountId", "phone");
                saveRows(connection, "INSERT INTO assets VALUES (?,?,?) ON CONFLICT(id) DO UPDATE SET payload=excluded.payload",
                        ClinicOperations.assets, "id", "room");
                saveRows(connection, "INSERT INTO supply_proposals VALUES (?,?,?,?) ON CONFLICT(id) DO UPDATE SET payload=excluded.payload",
                        ClinicOperations.proposals, "id", "assetId", "author");
                saveRows(connection, "INSERT INTO payrolls VALUES (?,?,?) ON CONFLICT(id) DO UPDATE SET payload=excluded.payload",
                        ClinicOperations.payroll, "id", "employeeId");
                saveRows(connection, "INSERT INTO payroll_items VALUES (?,?,?,?) ON CONFLICT(assignment_id) DO NOTHING",
                        ClinicOperations.payrollItems, "assignmentId", "payrollId", "amount");
                saveRows(connection, "INSERT INTO support_availability VALUES (?,?,?,?) ON CONFLICT(employee_id,date,shift) DO UPDATE SET payload=excluded.payload",
                        ClinicStaffing.availability, "employeeId", "date", "shift");
                saveRows(connection, "INSERT INTO shift_support VALUES (?,?,?,?,?,?,?) ON CONFLICT(id) DO UPDATE SET employee_id=excluded.employee_id,payload=excluded.payload",
                        ClinicStaffing.assignments, "id", "assignmentId", "employeeId", "date", "shift", "role");
                saveRows(connection, "INSERT INTO support_payroll_items VALUES (?,?,?,?) ON CONFLICT(support_id) DO NOTHING",
                        ClinicOperations.supportPayrollItems, "supportId", "payrollId", "amount");
                saveRows(connection, "INSERT INTO audit_logs VALUES (?,?) ON CONFLICT(id) DO NOTHING",
                        audit, "id");
                if (requestId != null) {
                    try (PreparedStatement processed = connection.prepareStatement("INSERT INTO processed_requests VALUES (?,?,?)")) {
                        processed.setInt(1, accountId);
                        processed.setString(2, requestId);
                        processed.setString(3, action);
                        processed.executeUpdate();
                    }
                }
                try (PreparedStatement settings = connection.prepareStatement(
                        "INSERT INTO clinic_settings(code,value) VALUES (?,?) ON CONFLICT(code) DO UPDATE SET value=excluded.value")) {
                    for (JSONObject row : ServerDatabase.settings) {
                        settings.setString(1, row.optString("code"));
                        settings.setString(2, row.optString("value"));
                        settings.addBatch();
                    }
                    settings.executeBatch();
                }
                ClinicCatalog.persist(connection);
                ClinicSchemaV2.synchronize(connection);
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể ghi cơ sở dữ liệu phòng khám.", e);
        } finally {
            ClinicCatalog.clear();
        }
    }

    private static void saveRows(Connection connection, String sql, List<JSONObject> rows, String... keys)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (JSONObject row : rows) {
                for (int i = 0; i < keys.length; i++) {
                    Object value = row.opt(keys[i]);
                    if (("email".equals(keys[i]) || "reference".equals(keys[i])) && "".equals(value)) value = null;
                    statement.setObject(i + 1, value);
                }
                statement.setString(keys.length + 1, row.toString());
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }
}
