package com.phongkham.server;

import org.json.JSONArray;
import org.json.JSONObject;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Tầng lưu trữ PostgreSQL (Docker) cho máy chủ Phòng Khám Lê Lợi.
 */
final class ClinicPostgresStore {
    private static final String URL = System.getProperty("clinic.db.url",
            System.getenv().getOrDefault("CLINIC_DB_URL", "jdbc:postgresql://localhost:5433/clinic_db"));
    private static final String USER = System.getProperty("clinic.db.user",
            System.getenv().getOrDefault("CLINIC_DB_USER", "postgres"));
    private static final String PASSWORD = System.getProperty("clinic.db.password",
            System.getenv().getOrDefault("CLINIC_DB_PASSWORD", "postgres"));

    private static final List<String> SCHEMA = List.of(
            "CREATE TABLE IF NOT EXISTS roles (code TEXT PRIMARY KEY)",
            """
            CREATE TABLE IF NOT EXISTS permissions (
                permission_id INTEGER PRIMARY KEY,
                permission_code TEXT NOT NULL UNIQUE,
                permission_name TEXT NOT NULL,
                object_name TEXT NOT NULL,
                description TEXT
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS role_permissions (
                role TEXT NOT NULL REFERENCES roles(code),
                action TEXT NOT NULL,
                access TEXT NOT NULL CHECK(access IN ('0','V','P','T')),
                PRIMARY KEY(role, action)
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS accounts (
                id INTEGER PRIMARY KEY,
                email TEXT UNIQUE,
                phone TEXT NOT NULL UNIQUE,
                role TEXT NOT NULL REFERENCES roles(code),
                payload TEXT NOT NULL
            )
            """,
            "CREATE UNIQUE INDEX IF NOT EXISTS uq_accounts_email_lower ON accounts(LOWER(email)) WHERE email IS NOT NULL",
            """
            CREATE TABLE IF NOT EXISTS patients (
                id INTEGER PRIMARY KEY,
                account_id INTEGER UNIQUE REFERENCES accounts(id),
                phone TEXT NOT NULL,
                payload TEXT NOT NULL,
                patient_code TEXT GENERATED ALWAYS AS ('BN-' || id::TEXT) STORED UNIQUE
            )
            """,
            "CREATE INDEX IF NOT EXISTS ix_patients_phone ON patients(phone)",
            "CREATE TABLE IF NOT EXISTS specialties (id INTEGER PRIMARY KEY, payload TEXT NOT NULL)",
            """
            CREATE TABLE IF NOT EXISTS doctor_profiles (
                id INTEGER PRIMARY KEY,
                account_id INTEGER NOT NULL UNIQUE REFERENCES accounts(id),
                specialty_id INTEGER NOT NULL REFERENCES specialties(id),
                payload TEXT NOT NULL
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS doctor_availability (
                doctor_id INTEGER NOT NULL REFERENCES doctor_profiles(id),
                date TEXT NOT NULL,
                shift TEXT NOT NULL,
                payload TEXT NOT NULL,
                PRIMARY KEY(doctor_id, date, shift)
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS rooms (
                room_id INTEGER PRIMARY KEY,
                room_code TEXT NOT NULL UNIQUE,
                room_name TEXT NOT NULL,
                room_type TEXT NOT NULL CHECK(room_type IN ('CLINIC','PROCEDURE','SUPPORT')),
                status TEXT NOT NULL CHECK(status IN ('ACTIVE','MAINTENANCE','INACTIVE')),
                capacity INTEGER NOT NULL CHECK(capacity > 0)
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS services (
                service_id INTEGER PRIMARY KEY,
                service_code TEXT NOT NULL UNIQUE,
                specialty_id INTEGER REFERENCES specialties(id),
                name TEXT NOT NULL,
                service_type TEXT NOT NULL CHECK(service_type IN ('CONSULTATION','DIAGNOSTIC','PROCEDURE')),
                body_region TEXT NOT NULL,
                price BIGINT NOT NULL CHECK(price >= 0),
                in_house INTEGER NOT NULL CHECK(in_house IN (0,1)),
                is_active INTEGER NOT NULL CHECK(is_active IN (0,1))
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS shifts (
                shift_id SERIAL PRIMARY KEY,
                shift_code TEXT NOT NULL UNIQUE,
                shift_date TEXT NOT NULL,
                shift_period TEXT NOT NULL CHECK(shift_period IN ('AM','PM')),
                shift_type TEXT NOT NULL CHECK(shift_type IN ('CLINIC','ON_CALL')),
                start_time TEXT NOT NULL,
                end_time TEXT NOT NULL CHECK(end_time > start_time),
                status TEXT NOT NULL DEFAULT 'PLANNED' CHECK(status IN ('PLANNED','LOCKED','CANCELLED')),
                UNIQUE(shift_date, shift_period, shift_type)
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS shift_assignments (
                id INTEGER PRIMARY KEY,
                doctor_id INTEGER NOT NULL REFERENCES doctor_profiles(id),
                date TEXT NOT NULL,
                shift TEXT NOT NULL,
                room TEXT NOT NULL,
                payload TEXT NOT NULL,
                shift_id INTEGER REFERENCES shifts(shift_id),
                room_id INTEGER REFERENCES rooms(room_id),
                UNIQUE(doctor_id, date, shift),
                UNIQUE(room, date, shift)
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS appointments (
                id INTEGER PRIMARY KEY,
                code TEXT NOT NULL UNIQUE,
                patient_id INTEGER NOT NULL REFERENCES patients(id),
                doctor_id INTEGER NOT NULL REFERENCES doctor_profiles(id),
                date TEXT NOT NULL,
                slot TEXT NOT NULL,
                status TEXT NOT NULL,
                queue_number INTEGER NOT NULL,
                service_id INTEGER REFERENCES services(service_id),
                assignment_id INTEGER REFERENCES shift_assignments(id),
                created_by INTEGER REFERENCES accounts(id),
                payload TEXT NOT NULL
            )
            """,
            "CREATE UNIQUE INDEX IF NOT EXISTS uq_patient_slot ON appointments(patient_id, date, slot) WHERE status NOT IN ('CANCELLED', 'NO_SHOW')",
            "CREATE UNIQUE INDEX IF NOT EXISTS uq_daily_queue ON appointments(date, queue_number) WHERE queue_number > 0",
            "CREATE INDEX IF NOT EXISTS ix_doctor_slots ON appointments(doctor_id, date, slot)",
            "CREATE INDEX IF NOT EXISTS ix_appointment_status_date ON appointments(status, date)",
            "CREATE TABLE IF NOT EXISTS medical_records (appointment_id INTEGER PRIMARY KEY REFERENCES appointments(id), payload TEXT NOT NULL)",
            """
            CREATE TABLE IF NOT EXISTS visit_amendments (
                id INTEGER PRIMARY KEY,
                appointment_id INTEGER NOT NULL REFERENCES medical_records(appointment_id),
                doctor_id INTEGER NOT NULL REFERENCES doctor_profiles(id),
                payload TEXT NOT NULL
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS vital_signs (
                vital_sign_id SERIAL PRIMARY KEY,
                appointment_id INTEGER NOT NULL UNIQUE REFERENCES appointments(id),
                patient_id INTEGER NOT NULL REFERENCES patients(id),
                height_cm DOUBLE PRECISION,
                weight_kg DOUBLE PRECISION,
                blood_pressure TEXT,
                temperature_c DOUBLE PRECISION,
                heart_rate INTEGER,
                spo2 INTEGER,
                warning_alert TEXT,
                measured_by INTEGER NOT NULL REFERENCES accounts(id),
                measured_at TEXT NOT NULL
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS service_orders (
                id INTEGER PRIMARY KEY,
                appointment_id INTEGER NOT NULL REFERENCES appointments(id),
                service_id INTEGER NOT NULL,
                catalog_service_id INTEGER REFERENCES services(service_id),
                payload TEXT NOT NULL,
                UNIQUE(appointment_id, service_id)
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS service_results (
                result_id SERIAL PRIMARY KEY,
                order_id INTEGER NOT NULL UNIQUE REFERENCES service_orders(id),
                result_text TEXT NOT NULL,
                attachment_ref TEXT,
                performed_by INTEGER REFERENCES accounts(id),
                external_provider TEXT,
                performed_at TEXT NOT NULL,
                confirmed_by INTEGER REFERENCES accounts(id)
            )
            """,
            "CREATE TABLE IF NOT EXISTS invoices (appointment_id INTEGER PRIMARY KEY REFERENCES appointments(id), amount BIGINT NOT NULL CHECK(amount >= 0), payload TEXT NOT NULL)",
            """
            CREATE TABLE IF NOT EXISTS invoice_items (
                invoice_item_id SERIAL PRIMARY KEY,
                invoice_id INTEGER NOT NULL REFERENCES invoices(appointment_id),
                service_order_id INTEGER UNIQUE REFERENCES service_orders(id),
                description TEXT NOT NULL,
                quantity INTEGER NOT NULL CHECK(quantity > 0),
                unit_price BIGINT NOT NULL CHECK(unit_price >= 0),
                line_total BIGINT NOT NULL CHECK(line_total = quantity * unit_price)
            )
            """,
            "CREATE UNIQUE INDEX IF NOT EXISTS uq_consultation_item ON invoice_items(invoice_id) WHERE service_order_id IS NULL",
            """
            CREATE TABLE IF NOT EXISTS payments (
                payment_id INTEGER PRIMARY KEY,
                appointment_id INTEGER NOT NULL REFERENCES invoices(appointment_id),
                payment_code TEXT NOT NULL UNIQUE,
                reference TEXT UNIQUE,
                amount BIGINT NOT NULL CHECK(amount > 0),
                payload TEXT NOT NULL
            )
            """,
            "CREATE INDEX IF NOT EXISTS ix_payments_invoice ON payments(appointment_id)",
            """
            CREATE TABLE IF NOT EXISTS payment_adjustments (
                id INTEGER PRIMARY KEY,
                payment_id INTEGER NOT NULL REFERENCES payments(payment_id),
                requested_by INTEGER NOT NULL REFERENCES accounts(id),
                amount BIGINT NOT NULL CHECK(amount > 0),
                status TEXT NOT NULL CHECK(status IN ('PENDING','APPROVED','REJECTED','APPLIED')),
                payload TEXT NOT NULL
            )
            """,
            "CREATE INDEX IF NOT EXISTS ix_adjustment_payment ON payment_adjustments(payment_id, status)",
            """
            CREATE TABLE IF NOT EXISTS follow_up_plans (
                id INTEGER PRIMARY KEY,
                origin_appointment_id INTEGER NOT NULL UNIQUE REFERENCES appointments(id),
                patient_id INTEGER NOT NULL REFERENCES patients(id),
                payload TEXT NOT NULL
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS follow_up_contacts (
                id INTEGER PRIMARY KEY,
                plan_id INTEGER NOT NULL REFERENCES follow_up_plans(id),
                account_id INTEGER NOT NULL REFERENCES accounts(id),
                payload TEXT NOT NULL
            )
            """,
            "CREATE TABLE IF NOT EXISTS handovers (id INTEGER PRIMARY KEY, date TEXT NOT NULL UNIQUE, payload TEXT NOT NULL)",
            """
            CREATE TABLE IF NOT EXISTS handover_items (
                handover_item_id SERIAL PRIMARY KEY,
                handover_id INTEGER NOT NULL REFERENCES handovers(id),
                appointment_id INTEGER NOT NULL REFERENCES appointments(id),
                group_status TEXT NOT NULL CHECK(group_status IN ('COMPLETED','IN_PROGRESS','WAITING')),
                situation_note TEXT,
                UNIQUE(handover_id, appointment_id)
            )
            """,
            "CREATE TABLE IF NOT EXISTS referrals (appointment_id INTEGER PRIMARY KEY REFERENCES appointments(id), payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS notifications (id INTEGER PRIMARY KEY, account_id INTEGER NOT NULL REFERENCES accounts(id), payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS employees (id INTEGER PRIMARY KEY, account_id INTEGER UNIQUE REFERENCES accounts(id), phone TEXT NOT NULL UNIQUE, payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS assets (id INTEGER PRIMARY KEY, room TEXT NOT NULL, payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS supply_proposals (id INTEGER PRIMARY KEY, asset_id INTEGER NOT NULL REFERENCES assets(id), author INTEGER NOT NULL REFERENCES accounts(id), payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS payrolls (id INTEGER PRIMARY KEY, employee_id INTEGER NOT NULL REFERENCES employees(id), payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS payroll_items (assignment_id INTEGER PRIMARY KEY REFERENCES shift_assignments(id), payroll_id INTEGER NOT NULL REFERENCES payrolls(id), amount BIGINT NOT NULL CHECK(amount > 0), payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS support_availability (employee_id INTEGER NOT NULL REFERENCES employees(id), date TEXT NOT NULL, shift TEXT NOT NULL CHECK(shift IN ('AM','PM')), payload TEXT NOT NULL, PRIMARY KEY(employee_id, date, shift))",
            """
            CREATE TABLE IF NOT EXISTS shift_support (
                id INTEGER PRIMARY KEY,
                assignment_id INTEGER NOT NULL REFERENCES shift_assignments(id),
                employee_id INTEGER NOT NULL REFERENCES employees(id),
                date TEXT NOT NULL,
                shift TEXT NOT NULL,
                role TEXT NOT NULL CHECK(role IN ('NURSE','STAFF')),
                payload TEXT NOT NULL,
                UNIQUE(assignment_id, role),
                UNIQUE(employee_id, date, shift)
            )
            """,
            "CREATE TABLE IF NOT EXISTS support_payroll_items (support_id INTEGER PRIMARY KEY REFERENCES shift_support(id), payroll_id INTEGER NOT NULL REFERENCES payrolls(id), amount BIGINT NOT NULL CHECK(amount > 0), payload TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS audit_logs (id INTEGER PRIMARY KEY, payload TEXT NOT NULL)",
            """
            CREATE TABLE IF NOT EXISTS substitutions (
                substitution_id INTEGER PRIMARY KEY REFERENCES audit_logs(id),
                assignment_id INTEGER NOT NULL REFERENCES shift_assignments(id),
                absent_employee_id INTEGER NOT NULL REFERENCES employees(id),
                replacement_employee_id INTEGER NOT NULL REFERENCES employees(id),
                reason TEXT NOT NULL,
                approved_by INTEGER NOT NULL REFERENCES accounts(id),
                status TEXT NOT NULL CHECK(status IN ('APPROVED')),
                created_at TEXT NOT NULL
            )
            """,
            "CREATE TABLE IF NOT EXISTS clinic_settings (code TEXT PRIMARY KEY, value TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS processed_requests (account_id INTEGER NOT NULL REFERENCES accounts(id), request_id TEXT NOT NULL, action TEXT NOT NULL, PRIMARY KEY(account_id, request_id))"
    );

    private ClinicPostgresStore() {}

    static {
        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException ignored) {}
        if ("Asia/Saigon".equals(java.util.TimeZone.getDefault().getID())) {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        }
    }

    static String jdbcUrl() {
        return URL;
    }

    static Connection open() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    static void initialize() {
        try (Connection connection = open(); Statement statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            for (String sql : SCHEMA) {
                statement.executeUpdate(sql);
            }
            statement.executeUpdate("""
                    INSERT INTO rooms VALUES
                        (1,'P101','Phòng 101','CLINIC','ACTIVE',3),
                        (2,'P102','Phòng 102','CLINIC','ACTIVE',3),
                        (3,'P103','Phòng 103','CLINIC','ACTIVE',3),
                        (4,'P104','Phòng 104','CLINIC','ACTIVE',3),
                        (5,'P105','Phòng 105','CLINIC','ACTIVE',3)
                    ON CONFLICT DO NOTHING
                    """);
            statement.executeUpdate("""
                    INSERT INTO services VALUES
                        (1,'US-MSK',NULL,'Siêu âm cơ xương khớp','DIAGNOSTIC','Cơ xương khớp',150000,1,1),
                        (2,'MOBILITY',NULL,'Kiểm tra chức năng vận động','DIAGNOSTIC','Cơ xương khớp',100000,1,1)
                    ON CONFLICT DO NOTHING
                    """);
            statement.executeUpdate("INSERT INTO clinic_settings VALUES ('cancellationHours','2') ON CONFLICT DO NOTHING");
            syncPermissions(connection);
            connection.commit();
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể kết nối hoặc khởi tạo PostgreSQL (" + URL + "): " + e.getMessage(), e);
        }
    }

    private static void syncPermissions(Connection connection) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement("INSERT INTO roles(code) VALUES (?) ON CONFLICT DO NOTHING")) {
            for (String role : ClinicPermissions.ROLES) {
                insert.setString(1, role);
                insert.addBatch();
            }
            insert.executeBatch();
        }
        try (PreparedStatement permissions = connection.prepareStatement(
                     "INSERT INTO permissions(permission_id,permission_code,permission_name,object_name) VALUES (?,?,?,?) ON CONFLICT DO NOTHING");
             PreparedStatement grants = connection.prepareStatement(
                     "INSERT INTO role_permissions(role,action,access) VALUES (?,?,?) ON CONFLICT(role,action) DO NOTHING")) {
            int permId = 1;
            for (String action : ClinicPermissions.RULES.keySet()) {
                permissions.setInt(1, permId++);
                permissions.setString(2, action);
                permissions.setString(3, action.replace('_', ' '));
                permissions.setString(4, action.split("_", 2)[0]);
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
        try (Connection connection = open()) {
            try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery("SELECT code, value FROM clinic_settings")) {
                ServerDatabase.settings.clear();
                while (rs.next()) {
                    ServerDatabase.settings.add(new JSONObject().put("code", rs.getString(1)).put("value", rs.getString(2)));
                }
            }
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
            loadRows(connection, "SELECT payload FROM support_availability ORDER BY employee_id, date", ClinicStaffing.availability);
            loadRows(connection, "SELECT payload FROM shift_support ORDER BY id", ClinicStaffing.assignments);
            loadRows(connection, "SELECT payload FROM support_payroll_items ORDER BY support_id", ClinicOperations.supportPayrollItems);
            loadRows(connection, "SELECT payload FROM audit_logs ORDER BY id DESC", audit);
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể đọc dữ liệu từ PostgreSQL.", e);
        }
    }

    private static void loadRows(Connection connection, String sql, List<JSONObject> rows) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet data = statement.executeQuery(sql)) {
            rows.clear();
            while (data.next()) rows.add(new JSONObject(data.getString(1)));
        }
    }

    static JSONArray catalog() {
        try (Connection connection = open();
             Statement query = connection.createStatement();
             ResultSet rows = query.executeQuery("""
                     SELECT service_id,service_code,name,service_type,body_region,price,COALESCE(specialty_id,0),in_house,is_active
                     FROM services ORDER BY service_id
                     """)) {
            JSONArray results = new JSONArray();
            while (rows.next()) {
                results.put(new JSONObject()
                        .put("id", rows.getInt(1))
                        .put("code", rows.getString(2))
                        .put("name", rows.getString(3))
                        .put("type", rows.getString(4))
                        .put("bodyRegion", rows.getString(5))
                        .put("fee", rows.getLong(6))
                        .put("specialtyId", rows.getInt(7))
                        .put("inHouse", rows.getInt(8))
                        .put("active", rows.getInt(9)));
            }
            return results;
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể đọc danh mục dịch vụ PostgreSQL.", e);
        }
    }

    static JSONArray rooms() {
        try (Connection connection = open();
             Statement query = connection.createStatement();
             ResultSet rows = query.executeQuery("SELECT room_id,room_code,room_name,room_type,status,capacity FROM rooms ORDER BY room_code")) {
            JSONArray results = new JSONArray();
            while (rows.next()) {
                results.put(new JSONObject()
                        .put("id", rows.getInt(1))
                        .put("code", rows.getString(2))
                        .put("name", rows.getString(3))
                        .put("type", rows.getString(4))
                        .put("status", rows.getString(5))
                        .put("capacity", rows.getInt(6)));
            }
            return results;
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể đọc danh mục phòng PostgreSQL.", e);
        }
    }

    static JSONArray services(int specialty, String type) {
        try (Connection connection = open();
             PreparedStatement query = connection.prepareStatement("""
                     SELECT service_id,service_code,name,body_region,price,in_house
                     FROM services WHERE is_active=1 AND service_type=? AND (specialty_id IS NULL OR specialty_id=?)
                     ORDER BY service_id
                     """)) {
            query.setString(1, type);
            query.setInt(2, specialty);
            JSONArray result = new JSONArray();
            try (ResultSet rows = query.executeQuery()) {
                while (rows.next()) {
                    result.put(new JSONObject()
                            .put("id", rows.getInt("service_id"))
                            .put("code", rows.getString("service_code"))
                            .put("name", rows.getString("name"))
                            .put("bodyRegion", rows.getString("body_region"))
                            .put("fee", rows.getLong("price"))
                            .put("inHouse", rows.getInt("in_house") == 1));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể đọc danh mục dịch vụ.", e);
        }
    }

    static int roomCapacity(String room) {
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

    static JSONArray invoiceItems(int visitId) {
        try (Connection connection = open();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT description,quantity,unit_price,line_total FROM invoice_items WHERE invoice_id=? ORDER BY invoice_item_id")) {
            query.setInt(1, visitId);
            JSONArray result = new JSONArray();
            try (ResultSet rows = query.executeQuery()) {
                while (rows.next()) {
                    result.put(new JSONObject()
                            .put("description", rows.getString("description"))
                            .put("quantity", rows.getInt("quantity"))
                            .put("unitPrice", rows.getLong("unit_price"))
                            .put("lineTotal", rows.getLong("line_total")));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể đọc dòng hóa đơn.", e);
        }
    }

    static boolean deleteRoomByCode(String code) {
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
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try {
                saveRows(connection, "INSERT INTO accounts(id,email,phone,role,payload) VALUES (?,?,?,?,?) ON CONFLICT(id) DO UPDATE SET email=excluded.email,phone=excluded.phone,role=excluded.role,payload=excluded.payload",
                        accounts, "id", "email", "phone", "role");
                saveRows(connection, "INSERT INTO patients(id,account_id,phone,payload) VALUES (?,?,?,?) ON CONFLICT(id) DO UPDATE SET account_id=excluded.account_id,phone=excluded.phone,payload=excluded.payload",
                        patients, "id", "accountId", "phone");
                saveRows(connection, "INSERT INTO specialties(id,payload) VALUES (?,?) ON CONFLICT(id) DO NOTHING",
                        specialties, "id");
                saveRows(connection, "INSERT INTO doctor_profiles(id,account_id,specialty_id,payload) VALUES (?,?,?,?) ON CONFLICT(id) DO UPDATE SET account_id=excluded.account_id,specialty_id=excluded.specialty_id,payload=excluded.payload",
                        doctors, "id", "userId", "specialtyId");
                saveRows(connection, "INSERT INTO doctor_availability(doctor_id,date,shift,payload) VALUES (?,?,?,?) ON CONFLICT(doctor_id,date,shift) DO UPDATE SET payload=excluded.payload",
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
                saveRows(connection, "INSERT INTO medical_records(appointment_id,payload) VALUES (?,?) ON CONFLICT(appointment_id) DO NOTHING",
                        records, "appointmentId");
                saveRows(connection, "INSERT INTO invoices(appointment_id,amount,payload) VALUES (?,?,?) ON CONFLICT(appointment_id) DO UPDATE SET amount=excluded.amount,payload=excluded.payload",
                        invoices, "appointmentId", "total");
                saveRows(connection, "INSERT INTO payments(payment_id,appointment_id,payment_code,reference,amount,payload) VALUES (?,?,?,?,?,?) ON CONFLICT(payment_id) DO NOTHING",
                        payments, "id", "appointmentId", "paymentCode", "reference", "amount");
                saveRows(connection, "INSERT INTO follow_up_plans(id,origin_appointment_id,patient_id,payload) VALUES (?,?,?,?) ON CONFLICT(id) DO UPDATE SET payload=excluded.payload",
                        ServerDatabase.followUps, "id", "originAppointmentId", "patientId");
                saveRows(connection, "INSERT INTO payment_adjustments(id,payment_id,requested_by,amount,status,payload) VALUES (?,?,?,?,?,?) ON CONFLICT(id) DO UPDATE SET status=excluded.status,payload=excluded.payload",
                        ServerDatabase.paymentAdjustments, "id", "paymentId", "requestedBy", "amount", "status");
                saveRows(connection, "INSERT INTO visit_amendments(id,appointment_id,doctor_id,payload) VALUES (?,?,?,?) ON CONFLICT(id) DO NOTHING",
                        ServerDatabase.visitAmendments, "id", "appointmentId", "doctorId");
                saveRows(connection, "INSERT INTO follow_up_contacts(id,plan_id,account_id,payload) VALUES (?,?,?,?) ON CONFLICT(id) DO NOTHING",
                        ServerDatabase.followUpContacts, "id", "planId", "accountId");
                saveRows(connection, "INSERT INTO service_orders(id,appointment_id,service_id,payload) VALUES (?,?,?,?) ON CONFLICT(id) DO UPDATE SET payload=excluded.payload",
                        ServerDatabase.serviceOrders, "id", "appointmentId", "serviceId");
                saveRows(connection, "INSERT INTO handovers(id,date,payload) VALUES (?,?,?) ON CONFLICT(id) DO UPDATE SET payload=excluded.payload",
                        ServerDatabase.handovers, "id", "date");
                saveRows(connection, "INSERT INTO referrals(appointment_id,payload) VALUES (?,?) ON CONFLICT(appointment_id) DO NOTHING",
                        ServerDatabase.referrals, "appointmentId");
                saveRows(connection, "INSERT INTO notifications(id,account_id,payload) VALUES (?,?,?) ON CONFLICT(id) DO UPDATE SET payload=excluded.payload",
                        ServerDatabase.notifications, "id", "accountId");
                saveRows(connection, "INSERT INTO employees(id,account_id,phone,payload) VALUES (?,?,?,?) ON CONFLICT(id) DO UPDATE SET account_id=excluded.account_id,phone=excluded.phone,payload=excluded.payload",
                        ClinicOperations.employees, "id", "accountId", "phone");
                saveRows(connection, "INSERT INTO assets(id,room,payload) VALUES (?,?,?) ON CONFLICT(id) DO UPDATE SET payload=excluded.payload",
                        ClinicOperations.assets, "id", "room");
                saveRows(connection, "INSERT INTO supply_proposals(id,asset_id,author,payload) VALUES (?,?,?,?) ON CONFLICT(id) DO UPDATE SET payload=excluded.payload",
                        ClinicOperations.proposals, "id", "assetId", "author");
                saveRows(connection, "INSERT INTO payrolls(id,employee_id,payload) VALUES (?,?,?) ON CONFLICT(id) DO UPDATE SET payload=excluded.payload",
                        ClinicOperations.payroll, "id", "employeeId");
                saveRows(connection, "INSERT INTO payroll_items(assignment_id,payroll_id,amount,payload) VALUES (?,?,?,?) ON CONFLICT(assignment_id) DO NOTHING",
                        ClinicOperations.payrollItems, "assignmentId", "payrollId", "amount");
                saveRows(connection, "INSERT INTO support_availability(employee_id,date,shift,payload) VALUES (?,?,?,?) ON CONFLICT(employee_id,date,shift) DO UPDATE SET payload=excluded.payload",
                        ClinicStaffing.availability, "employeeId", "date", "shift");
                saveRows(connection, "INSERT INTO shift_support(id,assignment_id,employee_id,date,shift,role,payload) VALUES (?,?,?,?,?,?,?) ON CONFLICT(id) DO UPDATE SET employee_id=excluded.employee_id,payload=excluded.payload",
                        ClinicStaffing.assignments, "id", "assignmentId", "employeeId", "date", "shift", "role");
                saveRows(connection, "INSERT INTO support_payroll_items(support_id,payroll_id,amount,payload) VALUES (?,?,?,?) ON CONFLICT(support_id) DO NOTHING",
                        ClinicOperations.supportPayrollItems, "supportId", "payrollId", "amount");
                saveRows(connection, "INSERT INTO audit_logs(id,payload) VALUES (?,?) ON CONFLICT(id) DO NOTHING",
                        audit, "id");
                if (requestId != null) {
                    try (PreparedStatement processed = connection.prepareStatement(
                            "INSERT INTO processed_requests(account_id,request_id,action) VALUES (?,?,?) ON CONFLICT DO NOTHING")) {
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
                synchronize(connection);
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Không thể ghi cơ sở dữ liệu PostgreSQL: " + e.getMessage(), e);
        } finally {
            ClinicCatalog.clear();
        }
    }

    private static void synchronize(Connection connection) throws SQLException {
        List<String> sync = List.of(
                """
                INSERT INTO services(service_id,service_code,specialty_id,name,service_type,body_region,price,in_house,is_active)
                SELECT 3,'BONE-DENSITY',id,'Đo mật độ xương','DIAGNOSTIC','Xương',200000,1,1
                FROM specialties WHERE id=6 ON CONFLICT DO NOTHING
                """,
                """
                INSERT INTO services(service_id,service_code,specialty_id,name,service_type,body_region,price,in_house,is_active)
                SELECT 100 + id,'CONSULT-' || id,id,payload::jsonb->>'name','CONSULTATION',
                       payload::jsonb->>'name',CASE id WHEN 2 THEN 300000 WHEN 5 THEN 200000 ELSE 200000 END,1,1
                FROM specialties ON CONFLICT DO NOTHING
                """,
                """
                INSERT INTO shifts(shift_code,shift_date,shift_period,shift_type,start_time,end_time)
                SELECT date || '-' || shift || '-' || (payload::jsonb->>'type'),date,shift,payload::jsonb->>'type',
                       CASE shift WHEN 'AM' THEN '07:00' ELSE '14:00' END,
                       CASE shift WHEN 'AM' THEN '14:00' ELSE '21:00' END
                FROM shift_assignments ON CONFLICT DO NOTHING
                """,
                """
                UPDATE shift_assignments SET
                    shift_id=(SELECT shift_id FROM shifts WHERE shift_code =
                        shift_assignments.date || '-' || shift_assignments.shift || '-' || (shift_assignments.payload::jsonb->>'type')),
                    room_id=(SELECT room_id FROM rooms WHERE room_code=shift_assignments.room)
                WHERE shift_id IS NULL OR room_id IS NULL
                """,
                "UPDATE service_orders SET catalog_service_id=service_id WHERE catalog_service_id IS NULL",
                """
                INSERT INTO vital_signs(appointment_id,patient_id,height_cm,weight_kg,blood_pressure,temperature_c,
                    heart_rate,spo2,warning_alert,measured_by,measured_at)
                SELECT id,patient_id,
                    (payload::jsonb->'vitals'->>'height')::double precision,
                    (payload::jsonb->'vitals'->>'weight')::double precision,
                    payload::jsonb->'vitals'->>'bloodPressure',
                    (payload::jsonb->'vitals'->>'temperature')::double precision,
                    (payload::jsonb->'vitals'->>'heartRate')::integer,
                    (payload::jsonb->'vitals'->>'spo2')::integer,
                    payload::jsonb->'vitals'->>'warning',
                    (payload::jsonb->'vitals'->>'recordedBy')::integer,
                    payload::jsonb->'vitals'->>'recordedAt'
                FROM appointments
                WHERE jsonb_typeof(payload::jsonb->'vitals')='object'
                ON CONFLICT(appointment_id) DO NOTHING
                """,
                """
                INSERT INTO service_results(order_id,result_text,attachment_ref,performed_by,external_provider,performed_at,confirmed_by)
                SELECT id,COALESCE(payload::jsonb->>'resultText','Đã xác nhận thực hiện'),
                    payload::jsonb->>'attachmentRef',
                    NULLIF(payload::jsonb->>'performedBy','')::integer,
                    payload::jsonb->>'externalProvider',
                    payload::jsonb->>'performedAt',
                    NULLIF(payload::jsonb->>'confirmedBy','')::integer
                FROM service_orders
                WHERE payload::jsonb->>'status'='COMPLETED' AND payload::jsonb->>'performedAt' IS NOT NULL
                ON CONFLICT(order_id) DO NOTHING
                """,
                """
                INSERT INTO invoice_items(invoice_id,description,quantity,unit_price,line_total)
                SELECT appointment_id,'Tiền khám',1,
                    (payload::jsonb->>'consultationFee')::bigint,
                    (payload::jsonb->>'consultationFee')::bigint
                FROM invoices
                ON CONFLICT DO NOTHING
                """,
                """
                INSERT INTO invoice_items(invoice_id,service_order_id,description,quantity,unit_price,line_total)
                SELECT i.appointment_id,o.id,o.payload::jsonb->>'name',1,
                    (o.payload::jsonb->>'fee')::bigint,(o.payload::jsonb->>'fee')::bigint
                FROM invoices i JOIN service_orders o ON o.appointment_id=i.appointment_id
                WHERE o.payload::jsonb->>'status'='COMPLETED' AND COALESCE(o.payload::jsonb->>'externalProvider','')=''
                ON CONFLICT DO NOTHING
                """
        );
        try (Statement st = connection.createStatement()) {
            for (String sql : sync) st.executeUpdate(sql);
        }
    }

    private static void saveRows(Connection connection, String sql, List<JSONObject> rows, String... keys)
            throws SQLException {
        if (rows.isEmpty()) return;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (JSONObject row : rows) {
                for (int i = 0; i < keys.length; i++) {
                    Object value = row.opt(keys[i]);
                    if (value == null || value == JSONObject.NULL) {
                        statement.setObject(i + 1, null);
                    } else if (("email".equals(keys[i]) || "reference".equals(keys[i])) && "".equals(value)) {
                        statement.setObject(i + 1, null);
                    } else if (value instanceof Number) {
                        statement.setLong(i + 1, ((Number) value).longValue());
                    } else {
                        statement.setObject(i + 1, value);
                    }
                }
                statement.setString(keys.length + 1, row.toString());
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    static List<String[]> tableStats() {
        List<String[]> list = new ArrayList<>();
        String sql = """
                SELECT c.relname, COALESCE(s.n_live_tup, 0)
                FROM pg_class c
                JOIN pg_namespace n ON n.oid = c.relnamespace
                LEFT JOIN pg_stat_user_tables s ON s.relname = c.relname
                WHERE n.nspname = 'public' AND c.relkind = 'r'
                ORDER BY c.relname
                """;
        try (Connection conn = open(); Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                String tbl = rs.getString(1);
                long approx = rs.getLong(2);
                long exact = approx;
                try (Statement cnt = conn.createStatement();
                     ResultSet crs = cnt.executeQuery("SELECT COUNT(*) FROM \"" + tbl.replace("\"", "\"\"") + "\"")) {
                    if (crs.next()) exact = crs.getLong(1);
                } catch (SQLException ignored) {}
                list.add(new String[]{tbl, String.valueOf(exact)});
            }
        } catch (SQLException e) {
            list.add(new String[]{"(Lỗi truy vấn PostgreSQL)", e.getMessage()});
        }
        return list;
    }
}
