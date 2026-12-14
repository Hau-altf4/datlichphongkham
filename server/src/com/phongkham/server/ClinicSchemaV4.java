package com.phongkham.server;

import java.sql.SQLException;
import java.sql.Statement;

final class ClinicSchemaV4 {
    private ClinicSchemaV4() {}

    static void migrate(Statement sql) throws SQLException {
        sql.executeUpdate("""
                CREATE TABLE patients_v4 (
                    id INTEGER PRIMARY KEY,
                    account_id INTEGER UNIQUE REFERENCES accounts(id),
                    phone TEXT NOT NULL,
                    payload TEXT NOT NULL,
                    patient_code TEXT GENERATED ALWAYS AS ('BN-' || id) STORED UNIQUE
                )
                """);
        sql.executeUpdate("INSERT INTO patients_v4(id,account_id,phone,payload) SELECT id,account_id,phone,payload FROM patients");
        sql.executeUpdate("DROP TABLE patients");
        sql.executeUpdate("ALTER TABLE patients_v4 RENAME TO patients");
        sql.executeUpdate("CREATE INDEX ix_patients_phone ON patients(phone)");
        sql.executeUpdate("ALTER TABLE appointments ADD COLUMN service_id INTEGER REFERENCES services(service_id)");
        sql.executeUpdate("ALTER TABLE appointments ADD COLUMN assignment_id INTEGER REFERENCES shift_assignments(id)");
        sql.executeUpdate("DROP INDEX uq_patient_slot");
        sql.executeUpdate("""
                UPDATE appointments
                SET service_id = coalesce(
                        (SELECT service_id FROM services
                         WHERE service_id = json_extract(appointments.payload, '$.serviceId')),
                        (SELECT CASE WHEN count(*) = 1 THEN min(s.service_id) END
                         FROM services s JOIN doctor_profiles d ON d.id = appointments.doctor_id
                         WHERE s.service_type = 'CONSULTATION' AND s.in_house = 1
                            AND (s.specialty_id = d.specialty_id OR s.specialty_id IS NULL)
                            AND s.price = json_extract(appointments.payload, '$.fee')
                            AND (coalesce(json_extract(appointments.payload, '$.serviceName'), '') = ''
                                 OR s.name = json_extract(appointments.payload, '$.serviceName')))),
                    assignment_id = coalesce(
                        (SELECT id FROM shift_assignments
                         WHERE id = json_extract(appointments.payload, '$.assignmentId')),
                        (SELECT CASE WHEN count(*) = 1 THEN min(shift.id) END
                         FROM shift_assignments shift
                         WHERE shift.doctor_id = appointments.doctor_id AND shift.date = appointments.date
                            AND shift.shift = CASE WHEN substr(appointments.slot, 1, 5) < '14:00' THEN 'AM' ELSE 'PM' END
                            AND (coalesce(json_extract(appointments.payload, '$.roomCode'), '') = ''
                                 OR shift.room = json_extract(appointments.payload, '$.roomCode')))),
                    status = CASE status
                        WHEN 'PENDING' THEN 'BOOKED'
                        WHEN 'CONFIRMED' THEN CASE WHEN queue_number > 0 THEN 'ARRIVED' ELSE 'BOOKED' END
                        WHEN 'WAITING' THEN 'ARRIVED'
                        WHEN 'CALLED' THEN 'ARRIVED'
                        WHEN 'EXAMINING' THEN 'IN_PROGRESS'
                        WHEN 'NOSHOW' THEN 'NO_SHOW'
                        ELSE status END
                """);
        sql.executeUpdate("""
                UPDATE appointments
                SET payload = json_patch(payload,
                    json_object('status', status, 'serviceId', service_id, 'assignmentId', assignment_id))
                """);
        sql.executeUpdate("""
                CREATE UNIQUE INDEX uq_patient_slot ON appointments(patient_id, date, slot)
                WHERE status NOT IN ('CANCELLED', 'NO_SHOW')
                """);
        sql.executeUpdate("""
                CREATE TRIGGER require_new_appointment_links BEFORE INSERT ON appointments
                WHEN (NEW.service_id IS NULL OR NEW.assignment_id IS NULL)
                    AND NOT EXISTS (SELECT 1 FROM appointments WHERE id = NEW.id)
                BEGIN
                    SELECT RAISE(ABORT, 'Appointment requires service and shift assignment');
                END
                """);
    }
}
