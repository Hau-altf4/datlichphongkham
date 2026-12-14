package com.phongkham.server;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

final class ClinicSchemaV2 {
    private static final List<String> MIGRATION = List.of(
            """
            ALTER TABLE patient_profiles RENAME TO patients
            """,
            """
            ALTER TABLE doctors RENAME TO doctor_profiles
            """,
            """
            ALTER TABLE availability RENAME TO doctor_availability
            """,
            """
            CREATE TABLE permissions (
                permission_id INTEGER PRIMARY KEY, permission_code TEXT NOT NULL UNIQUE,
                permission_name TEXT NOT NULL, object_name TEXT NOT NULL, description TEXT
            )
            """,
            """
            CREATE TABLE rooms (
                room_id INTEGER PRIMARY KEY, room_code TEXT NOT NULL UNIQUE, room_name TEXT NOT NULL,
                room_type TEXT NOT NULL CHECK(room_type IN ('CLINIC','PROCEDURE','SUPPORT')),
                status TEXT NOT NULL CHECK(status IN ('ACTIVE','MAINTENANCE','INACTIVE')),
                capacity INTEGER NOT NULL CHECK(capacity > 0)
            )
            """,
            """
            CREATE TABLE services (
                service_id INTEGER PRIMARY KEY, service_code TEXT NOT NULL UNIQUE,
                specialty_id INTEGER REFERENCES specialties(id), name TEXT NOT NULL,
                service_type TEXT NOT NULL CHECK(service_type IN ('CONSULTATION','DIAGNOSTIC','PROCEDURE')),
                body_region TEXT NOT NULL, price INTEGER NOT NULL CHECK(price >= 0),
                in_house INTEGER NOT NULL CHECK(in_house IN (0,1)), is_active INTEGER NOT NULL CHECK(is_active IN (0,1))
            )
            """,
            """
            CREATE TABLE shifts (
                shift_id INTEGER PRIMARY KEY, shift_code TEXT NOT NULL UNIQUE, shift_date TEXT NOT NULL,
                shift_period TEXT NOT NULL CHECK(shift_period IN ('AM','PM')),
                shift_type TEXT NOT NULL CHECK(shift_type IN ('CLINIC','ON_CALL')),
                start_time TEXT NOT NULL, end_time TEXT NOT NULL CHECK(end_time > start_time),
                status TEXT NOT NULL DEFAULT 'PLANNED' CHECK(status IN ('PLANNED','LOCKED','CANCELLED')),
                UNIQUE(shift_date,shift_period,shift_type)
            )
            """,
            """
            CREATE TABLE substitutions (
                substitution_id INTEGER PRIMARY KEY REFERENCES audit_logs(id),
                assignment_id INTEGER NOT NULL REFERENCES shift_assignments(id),
                absent_employee_id INTEGER NOT NULL REFERENCES employees(id),
                replacement_employee_id INTEGER NOT NULL REFERENCES employees(id),
                reason TEXT NOT NULL, approved_by INTEGER NOT NULL REFERENCES accounts(id),
                status TEXT NOT NULL CHECK(status IN ('APPROVED')), created_at TEXT NOT NULL,
                CHECK(absent_employee_id <> replacement_employee_id)
            )
            """,
            """
            CREATE TABLE vital_signs (
                vital_sign_id INTEGER PRIMARY KEY, appointment_id INTEGER NOT NULL UNIQUE REFERENCES appointments(id),
                patient_id INTEGER NOT NULL REFERENCES patients(id), height_cm REAL CHECK(height_cm > 0),
                weight_kg REAL CHECK(weight_kg > 0), blood_pressure TEXT, temperature_c REAL,
                heart_rate INTEGER CHECK(heart_rate > 0), spo2 INTEGER CHECK(spo2 BETWEEN 1 AND 100),
                warning_alert TEXT, measured_by INTEGER NOT NULL REFERENCES accounts(id), measured_at TEXT NOT NULL
            )
            """,
            """
            CREATE TABLE service_results (
                result_id INTEGER PRIMARY KEY, order_id INTEGER NOT NULL UNIQUE REFERENCES service_orders(id),
                result_text TEXT NOT NULL, attachment_ref TEXT,
                performed_by INTEGER REFERENCES accounts(id), external_provider TEXT,
                performed_at TEXT NOT NULL, confirmed_by INTEGER REFERENCES accounts(id)
            )
            """,
            """
            CREATE TABLE invoice_items (
                invoice_item_id INTEGER PRIMARY KEY, invoice_id INTEGER NOT NULL REFERENCES invoices(appointment_id),
                service_order_id INTEGER UNIQUE REFERENCES service_orders(id), description TEXT NOT NULL,
                quantity INTEGER NOT NULL CHECK(quantity > 0), unit_price INTEGER NOT NULL CHECK(unit_price >= 0),
                line_total INTEGER NOT NULL CHECK(line_total = quantity * unit_price)
            )
            """,
            """
            CREATE UNIQUE INDEX uq_consultation_item ON invoice_items(invoice_id) WHERE service_order_id IS NULL
            """,
            """
            CREATE TABLE handover_items (
                handover_item_id INTEGER PRIMARY KEY, handover_id INTEGER NOT NULL REFERENCES handovers(id),
                appointment_id INTEGER NOT NULL REFERENCES appointments(id),
                group_status TEXT NOT NULL CHECK(group_status IN ('COMPLETED','IN_PROGRESS','WAITING')),
                situation_note TEXT, UNIQUE(handover_id,appointment_id)
            )
            """,
            """
            CREATE INDEX ix_appointment_status_date ON appointments(status,date)
            """,
            """
            CREATE INDEX ix_audit_action_time ON audit_logs(json_extract(payload,'$.action'),json_extract(payload,'$.timestamp'))
            """,
            """
            INSERT INTO rooms VALUES (1,'P101','Phòng 101','CLINIC','ACTIVE',3),(2,'P102','Phòng 102','CLINIC','ACTIVE',3),
                (3,'P103','Phòng 103','CLINIC','ACTIVE',3),(4,'P104','Phòng 104','CLINIC','ACTIVE',3),(5,'P105','Phòng 105','CLINIC','ACTIVE',3)
            """,
            """
            INSERT INTO services VALUES (1,'US-MSK',NULL,'Siêu âm cơ xương khớp','DIAGNOSTIC','Cơ xương khớp',150000,1,1),
                (2,'MOBILITY',NULL,'Kiểm tra chức năng vận động','DIAGNOSTIC','Cơ xương khớp',100000,1,1)
            """,
            """
            INSERT INTO services SELECT 3,'BONE-DENSITY',id,'Đo mật độ xương','DIAGNOSTIC','Xương',200000,1,1 FROM specialties WHERE id=6
            """,
            """
            INSERT INTO services SELECT 100 + id,'CONSULT-' || id,id,json_extract(payload,'$.name'),'CONSULTATION',
                json_extract(payload,'$.name'),CASE id WHEN 2 THEN 300000 WHEN 5 THEN 200000 ELSE 200000 END,1,1 FROM specialties
            """,
            """
            ALTER TABLE shift_assignments ADD COLUMN shift_id INTEGER REFERENCES shifts(shift_id)
            """,
            """
            ALTER TABLE shift_assignments ADD COLUMN room_id INTEGER REFERENCES rooms(room_id)
            """,
            """
            ALTER TABLE service_orders ADD COLUMN catalog_service_id INTEGER REFERENCES services(service_id)
            """
    );

    private static final List<String> SYNC = List.of(
            """
            INSERT OR IGNORE INTO services SELECT 3,'BONE-DENSITY',id,'Đo mật độ xương','DIAGNOSTIC','Xương',200000,1,1
                FROM specialties WHERE id=6
            """,
            """
            INSERT OR IGNORE INTO services SELECT 100 + id,'CONSULT-' || id,id,json_extract(payload,'$.name'),'CONSULTATION',
                json_extract(payload,'$.name'),CASE id WHEN 2 THEN 300000 WHEN 5 THEN 200000 ELSE 200000 END,1,1 FROM specialties
            """,
            """
            INSERT OR IGNORE INTO shifts(shift_code,shift_date,shift_period,shift_type,start_time,end_time)
                SELECT date || '-' || shift || '-' || json_extract(payload,'$.type'),date,shift,json_extract(payload,'$.type'),
                       CASE shift WHEN 'AM' THEN '07:00' ELSE '14:00' END, CASE shift WHEN 'AM' THEN '14:00' ELSE '21:00' END
                FROM shift_assignments
            """,
            """
            UPDATE shift_assignments SET shift_id=(SELECT shift_id FROM shifts WHERE shift_code =
                shift_assignments.date || '-' || shift_assignments.shift || '-' || json_extract(shift_assignments.payload,'$.type')),
                room_id=(SELECT room_id FROM rooms WHERE room_code=shift_assignments.room) WHERE shift_id IS NULL OR room_id IS NULL
            """,
            """
            UPDATE service_orders SET catalog_service_id=service_id WHERE catalog_service_id IS NULL
            """,
            """
            INSERT OR IGNORE INTO substitutions
                SELECT a.id, sa.id, old.id, replacement.id, json_extract(a.payload,'$.after.reason'),
                       json_extract(a.payload,'$.userId'), 'APPROVED', json_extract(a.payload,'$.timestamp')
                FROM audit_logs a JOIN shift_assignments sa ON sa.id=json_extract(a.payload,'$.objectId')
                JOIN doctor_profiles old_doc ON old_doc.id=json_extract(a.payload,'$.before.doctorId')
                JOIN doctor_profiles new_doc ON new_doc.id=json_extract(a.payload,'$.after.doctorId')
                JOIN employees old ON old.account_id=old_doc.account_id
                JOIN employees replacement ON replacement.account_id=new_doc.account_id
                WHERE json_extract(a.payload,'$.action')='SHIFT_REPLACE'
            """,
            """
            INSERT OR IGNORE INTO vital_signs(appointment_id,patient_id,height_cm,weight_kg,blood_pressure,temperature_c,
                heart_rate,spo2,warning_alert,measured_by,measured_at)
                SELECT id,patient_id,json_extract(payload,'$.vitals.height'),json_extract(payload,'$.vitals.weight'),
                  json_extract(payload,'$.vitals.bloodPressure'),json_extract(payload,'$.vitals.temperature'),
                  json_extract(payload,'$.vitals.heartRate'),json_extract(payload,'$.vitals.spo2'),
                  json_extract(payload,'$.vitals.warning'),json_extract(payload,'$.vitals.recordedBy'),json_extract(payload,'$.vitals.recordedAt')
                FROM appointments WHERE json_type(payload,'$.vitals')='object'
            """,
            """
            INSERT OR IGNORE INTO service_results(order_id,result_text,attachment_ref,performed_by,external_provider,performed_at,confirmed_by)
                SELECT id,coalesce(json_extract(payload,'$.resultText'),'Đã xác nhận thực hiện'),
                  json_extract(payload,'$.attachmentRef'),json_extract(payload,'$.performedBy'),json_extract(payload,'$.externalProvider'),
                  json_extract(payload,'$.performedAt'),json_extract(payload,'$.confirmedBy')
                FROM service_orders WHERE json_extract(payload,'$.status')='COMPLETED' AND json_extract(payload,'$.performedAt') IS NOT NULL
            """,
            """
            INSERT OR IGNORE INTO invoice_items(invoice_id,description,quantity,unit_price,line_total)
                SELECT appointment_id,'Tiền khám',1,json_extract(payload,'$.consultationFee'),json_extract(payload,'$.consultationFee')
                FROM invoices
            """,
            """
            INSERT OR IGNORE INTO invoice_items(invoice_id,service_order_id,description,quantity,unit_price,line_total)
                SELECT i.appointment_id,o.id,json_extract(o.payload,'$.name'),1,json_extract(o.payload,'$.fee'),json_extract(o.payload,'$.fee')
                FROM invoices i JOIN service_orders o ON o.appointment_id=i.appointment_id
                WHERE json_extract(o.payload,'$.status')='COMPLETED' AND coalesce(json_extract(o.payload,'$.externalProvider'),'')=''
            """,
            """
            INSERT OR IGNORE INTO handover_items(handover_id,appointment_id,group_status,situation_note)
                SELECT h.id,a.id,groups.status,
                  CASE groups.status WHEN 'IN_PROGRESS' THEN json_extract(h.payload,'$.notes') ELSE NULL END
                FROM handovers h CROSS JOIN (
                  SELECT 'COMPLETED' AS status, '$.completed' AS attribute
                  UNION ALL SELECT 'IN_PROGRESS','$.inProgress' UNION ALL SELECT 'WAITING','$.waiting'
                ) groups JOIN json_each(h.payload,groups.attribute) entry
                JOIN appointments a ON a.code=json_extract(entry.value,'$.code')
            """
    );

    private ClinicSchemaV2() {}

    static void migrate(Statement statement) throws SQLException {
        for (String sql : MIGRATION) statement.executeUpdate(sql);
        synchronize(statement);
    }

    static void synchronize(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            synchronize(statement);
        }
    }

    private static void synchronize(Statement statement) throws SQLException {
        for (String sql : SYNC) statement.executeUpdate(sql);
    }
}
