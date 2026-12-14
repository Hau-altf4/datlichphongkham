package com.phongkham.server;

import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

final class ClinicSchemaV5 {
    private ClinicSchemaV5() {}

    static void migrate(Statement sql) throws SQLException {
        List<String> appointmentColumns = List.of(
                "appointment_id INTEGER GENERATED ALWAYS AS (id) VIRTUAL",
                "appointment_code TEXT GENERATED ALWAYS AS (code) VIRTUAL",
                "appointment_date TEXT GENERATED ALWAYS AS (date) VIRTUAL",
                "start_time TEXT GENERATED ALWAYS AS (substr(slot, 1, 5)) VIRTUAL",
                "end_time TEXT GENERATED ALWAYS AS (substr(slot, -5)) VIRTUAL",
                """
                appointment_type TEXT GENERATED ALWAYS AS (
                    CASE
                        WHEN json_extract(payload, '$.appointmentType') = 'Tái khám'
                          OR json_extract(payload, '$.followUpPlanId') > 0 THEN 'FOLLOW_UP'
                        WHEN json_extract(payload, '$.appointmentType') = 'Khám không hẹn' THEN 'WALK_IN'
                        ELSE 'FIRST_VISIT'
                    END
                ) VIRTUAL
                """,
                "symptoms TEXT GENERATED ALWAYS AS (nullif(json_extract(payload, '$.symptoms'), '')) VIRTUAL",
                "cancel_reason TEXT GENERATED ALWAYS AS (nullif(json_extract(payload, '$.cancelReason'), '')) VIRTUAL",
                "created_by INTEGER REFERENCES accounts(id)"
        );
        for (String column : appointmentColumns) {
            sql.executeUpdate("ALTER TABLE appointments ADD COLUMN " + column);
        }
        sql.executeUpdate("""
                UPDATE appointments
                SET created_by = (
                    SELECT accounts.id
                    FROM audit_logs AS audit
                    JOIN accounts ON accounts.id = json_extract(audit.payload, '$.userId')
                    WHERE json_extract(audit.payload, '$.action') IN ('APPOINTMENT_CREATE', 'BOOK_APPOINTMENT')
                      AND json_extract(audit.payload, '$.objectId') = appointments.id
                    ORDER BY audit.id
                    LIMIT 1
                )
                """);
        sql.executeUpdate("""
                UPDATE appointments
                SET payload = json_set(payload, '$.createdBy', created_by)
                WHERE created_by IS NOT NULL
                """);
        sql.executeUpdate("""
                CREATE TRIGGER require_new_appointment_creator BEFORE INSERT ON appointments
                WHEN NEW.created_by IS NULL
                    AND NOT EXISTS (SELECT 1 FROM appointments WHERE id = NEW.id)
                BEGIN
                    SELECT RAISE(ABORT, 'Appointment requires creator account');
                END
                """);
    }
}
