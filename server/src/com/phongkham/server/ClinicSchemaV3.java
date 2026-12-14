package com.phongkham.server;

import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

final class ClinicSchemaV3 {
    private static final List<String> MIGRATION = List.of(
            """
            ALTER TABLE payments RENAME TO payments_v1
            """,
            """
            CREATE TABLE payments (payment_id INTEGER PRIMARY KEY, appointment_id INTEGER NOT NULL REFERENCES invoices(appointment_id),
                payment_code TEXT NOT NULL UNIQUE, reference TEXT UNIQUE, amount INTEGER NOT NULL CHECK(amount > 0), payload TEXT NOT NULL)
            """,
            """
            INSERT INTO payments(payment_id,appointment_id,payment_code,amount,payload)
                SELECT appointment_id,appointment_id,'PAY-' || appointment_id,amount,
                   json_set(payload,'$.id',appointment_id,'$.paymentCode','PAY-' || appointment_id)
                FROM payments_v1 WHERE amount > 0
            """,
            """
            DROP TABLE payments_v1
            """,
            """
            CREATE INDEX ix_payments_invoice ON payments(appointment_id)
            """,
            """
            CREATE TABLE payment_adjustments (id INTEGER PRIMARY KEY, payment_id INTEGER NOT NULL REFERENCES payments(payment_id),
                requested_by INTEGER NOT NULL REFERENCES accounts(id), amount INTEGER NOT NULL CHECK(amount > 0),
                status TEXT NOT NULL CHECK(status IN ('PENDING','APPROVED','REJECTED','APPLIED')), payload TEXT NOT NULL)
            """,
            """
            CREATE INDEX ix_adjustment_payment ON payment_adjustments(payment_id,status)
            """,
            """
            CREATE TABLE visit_amendments (id INTEGER PRIMARY KEY, appointment_id INTEGER NOT NULL REFERENCES medical_records(appointment_id),
                doctor_id INTEGER NOT NULL REFERENCES doctor_profiles(id), payload TEXT NOT NULL)
            """,
            """
            CREATE TABLE follow_up_contacts (id INTEGER PRIMARY KEY, plan_id INTEGER NOT NULL REFERENCES follow_up_plans(id),
                account_id INTEGER NOT NULL REFERENCES accounts(id), payload TEXT NOT NULL)
            """,
            """
            CREATE TABLE clinic_settings (code TEXT PRIMARY KEY, value TEXT NOT NULL)
            """,
            """
            INSERT INTO clinic_settings VALUES ('cancellationHours','2')
            """,
            """
            CREATE TABLE support_availability (employee_id INTEGER NOT NULL REFERENCES employees(id), date TEXT NOT NULL,
                shift TEXT NOT NULL CHECK(shift IN ('AM','PM')), payload TEXT NOT NULL, PRIMARY KEY(employee_id,date,shift))
            """,
            """
            CREATE TABLE shift_support (id INTEGER PRIMARY KEY, assignment_id INTEGER NOT NULL REFERENCES shift_assignments(id),
                employee_id INTEGER NOT NULL REFERENCES employees(id), date TEXT NOT NULL, shift TEXT NOT NULL,
                role TEXT NOT NULL CHECK(role IN ('NURSE','STAFF')), payload TEXT NOT NULL,
                UNIQUE(assignment_id,role), UNIQUE(employee_id,date,shift))
            """,
            """
            CREATE TABLE support_payroll_items (support_id INTEGER PRIMARY KEY REFERENCES shift_support(id),
                payroll_id INTEGER NOT NULL REFERENCES payrolls(id), amount INTEGER NOT NULL CHECK(amount > 0), payload TEXT NOT NULL)
            """
    );

    private ClinicSchemaV3() {}

    static void migrate(Statement statement) throws SQLException {
        for (String sql : MIGRATION) statement.executeUpdate(sql);
    }
}
