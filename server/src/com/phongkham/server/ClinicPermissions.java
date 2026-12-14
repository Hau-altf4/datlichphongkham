package com.phongkham.server;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ClinicPermissions {
    enum Access {
        NONE("0"),
        VIEW("V"),
        PROCESS("P"),
        TRANSACT("T");

        final String code;

        Access(String code) {
            this.code = code;
        }
    }

    static final List<String> ROLES = List.of(
            "OWNER", "ADMIN", "HR_MANAGER", "OPS_MANAGER", "DOCTOR",
            "NURSE", "STAFF", "PATIENT", "ACCOUNTANT", "FACILITY", "RECEPTIONIST"
    );

    static final Map<String, Map<String, Access>> RULES = buildRules();

    private ClinicPermissions() {}

    static boolean known(String action) {
        return action != null && RULES.containsKey(action);
    }

    static Access get(String role, String action) {
        if (role == null || action == null) return Access.NONE;
        Map<String, Access> grants = RULES.get(action);
        if (grants == null) return Access.NONE;
        return grants.getOrDefault(role, Access.NONE);
    }

    private static Map<String, Map<String, Access>> buildRules() {
        Map<String, Map<String, Access>> m = new LinkedHashMap<>();

        put(m, "ACCOUNT_CREATE_EMPLOYEE", Map.of("OWNER", Access.TRANSACT));
        put(m, "ACCOUNT_LIST", Map.of("OWNER", Access.VIEW, "ADMIN", Access.VIEW));
        put(m, "ACCOUNT_SET_LOCK", Map.of("OWNER", Access.PROCESS, "ADMIN", Access.PROCESS));
        put(m, "ACCOUNT_SET_ROLE", Map.of("OWNER", Access.TRANSACT));

        put(m, "APPOINTMENT_CANCEL", Map.of("PATIENT", Access.PROCESS, "STAFF", Access.PROCESS, "RECEPTIONIST", Access.PROCESS));
        put(m, "APPOINTMENT_CHECK_IN", Map.of("STAFF", Access.PROCESS, "RECEPTIONIST", Access.PROCESS, "NURSE", Access.PROCESS));
        put(m, "APPOINTMENT_CREATE", Map.of("PATIENT", Access.PROCESS, "STAFF", Access.PROCESS, "RECEPTIONIST", Access.PROCESS));
        put(m, "APPOINTMENT_LIST_OWN", Map.of("PATIENT", Access.VIEW));
        put(m, "APPOINTMENT_RESCHEDULE", Map.of("PATIENT", Access.PROCESS, "STAFF", Access.PROCESS, "RECEPTIONIST", Access.PROCESS));
        put(m, "APPOINTMENT_UPDATE_STATUS", Map.of("DOCTOR", Access.PROCESS));

        put(m, "ASSET_ADD", Map.of("OPS_MANAGER", Access.TRANSACT, "FACILITY", Access.TRANSACT));
        put(m, "ASSET_COUNT", Map.of("OPS_MANAGER", Access.PROCESS, "FACILITY", Access.PROCESS));
        put(m, "ASSET_LIST", Map.of("OWNER", Access.VIEW, "OPS_MANAGER", Access.VIEW, "NURSE", Access.VIEW, "FACILITY", Access.VIEW));
        put(m, "ASSET_SET_STATUS", Map.of("OPS_MANAGER", Access.PROCESS, "NURSE", Access.PROCESS, "FACILITY", Access.PROCESS));

        putAll(m, "AUTH_CHANGE_PASSWORD", Access.PROCESS);
        putAll(m, "AUTH_LOGOUT", Access.PROCESS);
        put(m, "AVAILABILITY_SET", Map.of("DOCTOR", Access.PROCESS));

        put(m, "BILLING_QUEUE", Map.of("ACCOUNTANT", Access.VIEW));
        put(m, "CATALOG_LIST", Map.of("OWNER", Access.VIEW, "OPS_MANAGER", Access.VIEW));
        put(m, "CATALOG_SERVICE_SAVE", Map.of("OWNER", Access.TRANSACT, "OPS_MANAGER", Access.TRANSACT));

        put(m, "CLINICAL_GET_CONTEXT", Map.of("DOCTOR", Access.VIEW));
        put(m, "CLINICAL_NURSE_QUEUE", Map.of("NURSE", Access.VIEW));
        put(m, "CLINICAL_SERVICE_QUEUE", Map.of("NURSE", Access.VIEW));
        put(m, "CLINIC_SET_CANCELLATION_HOURS", Map.of("OWNER", Access.TRANSACT));

        put(m, "EMPLOYEE_LIST", Map.of("OWNER", Access.VIEW, "HR_MANAGER", Access.VIEW, "ACCOUNTANT", Access.VIEW));
        put(m, "EMPLOYEE_SAVE", Map.of("HR_MANAGER", Access.PROCESS));
        put(m, "EMPLOYEE_REVIEW", Map.of("OWNER", Access.TRANSACT));
        put(m, "EMPLOYEE_SET_RATE", Map.of("OWNER", Access.TRANSACT));

        put(m, "FOLLOW_UP_CONTACT", Map.of("STAFF", Access.PROCESS, "RECEPTIONIST", Access.PROCESS));
        put(m, "FOLLOW_UP_LIST", Map.of("PATIENT", Access.VIEW, "STAFF", Access.VIEW, "RECEPTIONIST", Access.VIEW));

        put(m, "GET_ALL_APPOINTMENTS", Map.of("STAFF", Access.VIEW, "RECEPTIONIST", Access.VIEW, "NURSE", Access.VIEW));
        put(m, "GET_AUDIT_LOGS", Map.of("OWNER", Access.VIEW, "ADMIN", Access.VIEW));
        putAll(m, "GET_AVAILABLE_SLOTS", Access.VIEW);
        putAll(m, "GET_CONSULTATION_SERVICES", Access.VIEW);
        putAll(m, "GET_DOCTORS", Access.VIEW);
        put(m, "GET_DOCTOR_APPOINTMENTS", Map.of("DOCTOR", Access.VIEW));
        put(m, "GET_MEDICAL_RECORD", Map.of("DOCTOR", Access.VIEW, "PATIENT", Access.VIEW));
        putAll(m, "GET_SPECIALTIES", Access.VIEW);

        put(m, "HANDOVER_ACCEPT", Map.of("STAFF", Access.PROCESS, "RECEPTIONIST", Access.PROCESS));
        put(m, "HANDOVER_CREATE", Map.of("STAFF", Access.PROCESS, "RECEPTIONIST", Access.PROCESS));
        put(m, "HANDOVER_GET", Map.of("STAFF", Access.VIEW, "RECEPTIONIST", Access.VIEW));

        put(m, "INVOICE_CREATE", Map.of("ACCOUNTANT", Access.PROCESS));
        put(m, "INVOICE_GET", Map.of("ACCOUNTANT", Access.VIEW));

        put(m, "MEDICAL_RECORD_AMEND", Map.of("DOCTOR", Access.PROCESS));
        put(m, "MEDICAL_RECORD_FINALIZE", Map.of("DOCTOR", Access.PROCESS));

        putAll(m, "NOTIFICATION_LIST", Access.VIEW);
        putAll(m, "NOTIFICATION_MARK_READ", Access.PROCESS);

        put(m, "PATIENT_LOOKUP", Map.of("STAFF", Access.VIEW, "RECEPTIONIST", Access.VIEW));
        put(m, "PATIENT_PROFILE_GET", Map.of("PATIENT", Access.VIEW));
        put(m, "PATIENT_PROFILE_UPDATE", Map.of("PATIENT", Access.PROCESS));

        put(m, "PAYMENT_ADJUSTMENT_APPLY", Map.of("ACCOUNTANT", Access.PROCESS));
        put(m, "PAYMENT_ADJUSTMENT_LIST", Map.of("OWNER", Access.VIEW, "ACCOUNTANT", Access.VIEW));
        put(m, "PAYMENT_ADJUSTMENT_REQUEST", Map.of("ACCOUNTANT", Access.PROCESS));
        put(m, "PAYMENT_ADJUSTMENT_REVIEW", Map.of("OWNER", Access.TRANSACT));
        put(m, "PAYMENT_CREATE", Map.of("ACCOUNTANT", Access.PROCESS));

        put(m, "PAYROLL_LIST", Map.of("OWNER", Access.VIEW, "OPS_MANAGER", Access.VIEW, "ACCOUNTANT", Access.VIEW));
        put(m, "PAYROLL_PREPARE", Map.of("ACCOUNTANT", Access.PROCESS));
        put(m, "PAYROLL_TRANSITION", Map.of("OWNER", Access.PROCESS, "OPS_MANAGER", Access.PROCESS, "ACCOUNTANT", Access.PROCESS));

        put(m, "PROPOSAL_CREATE", Map.of("NURSE", Access.PROCESS, "FACILITY", Access.PROCESS));
        put(m, "PROPOSAL_EXPENSE", Map.of("ACCOUNTANT", Access.PROCESS));
        put(m, "PROPOSAL_LIST", Map.of("OWNER", Access.VIEW, "OPS_MANAGER", Access.VIEW, "NURSE", Access.VIEW, "FACILITY", Access.VIEW));
        put(m, "PROPOSAL_REVIEW", Map.of("OWNER", Access.TRANSACT));

        put(m, "REFERRAL_CREATE", Map.of("DOCTOR", Access.PROCESS));
        put(m, "REFERRAL_GET", Map.of("DOCTOR", Access.VIEW, "PATIENT", Access.VIEW));

        put(m, "REPORT_SUMMARY", Map.of("OWNER", Access.VIEW));
        put(m, "ROOM_LIST", Map.of("OWNER", Access.VIEW, "OPS_MANAGER", Access.VIEW, "ADMIN", Access.VIEW));
        put(m, "ROOM_SAVE", Map.of("OWNER", Access.TRANSACT, "OPS_MANAGER", Access.TRANSACT, "ADMIN", Access.TRANSACT));
        put(m, "ROOM_DELETE", Map.of("OWNER", Access.TRANSACT, "ADMIN", Access.TRANSACT));

        put(m, "ADMIN_DASHBOARD_SUMMARY", Map.of("OWNER", Access.VIEW, "ADMIN", Access.VIEW));
        put(m, "DOCTOR_SAVE", Map.of("OWNER", Access.TRANSACT, "ADMIN", Access.TRANSACT, "DOCTOR", Access.PROCESS));
        put(m, "DOCTOR_DELETE", Map.of("OWNER", Access.TRANSACT, "ADMIN", Access.TRANSACT));
        put(m, "CLINIC_CONFIG_GET", Map.of("OWNER", Access.VIEW, "ADMIN", Access.VIEW));
        put(m, "CLINIC_CONFIG_SET", Map.of("OWNER", Access.TRANSACT, "ADMIN", Access.TRANSACT));
        put(m, "ADMIN_SHIFT_LIST", Map.of("OWNER", Access.VIEW, "ADMIN", Access.VIEW, "OPS_MANAGER", Access.VIEW, "HR_MANAGER", Access.VIEW));
        put(m, "ADMIN_SHIFT_SAVE", Map.of("OWNER", Access.TRANSACT, "ADMIN", Access.TRANSACT, "HR_MANAGER", Access.TRANSACT));
        put(m, "ADMIN_SHIFT_DELETE", Map.of("OWNER", Access.TRANSACT, "ADMIN", Access.TRANSACT, "HR_MANAGER", Access.TRANSACT));
        put(m, "OWNER_DOCTOR_INCOME_LIST", Map.of("OWNER", Access.VIEW));
        put(m, "DOCTOR_COMMISSION_SET", Map.of("OWNER", Access.TRANSACT));
        put(m, "DOCTOR_PAYOUT_LOG", Map.of("OWNER", Access.TRANSACT));
        put(m, "OWNER_INVOICE_LIST", Map.of("OWNER", Access.VIEW, "ACCOUNTANT", Access.VIEW));
        put(m, "OWNER_INVOICE_COLLECT", Map.of("OWNER", Access.TRANSACT, "ACCOUNTANT", Access.TRANSACT));
        put(m, "OWNER_STAFF_SCHEDULE", Map.of("OWNER", Access.VIEW, "HR_MANAGER", Access.VIEW, "OPS_MANAGER", Access.VIEW, "ADMIN", Access.VIEW));
        put(m, "DOCTOR_LEAVE_SET", Map.of("DOCTOR", Access.PROCESS));
        put(m, "DOCTOR_DAY_SLOTS_LIST", Map.of("DOCTOR", Access.VIEW));
        put(m, "DOCTOR_SLOT_TOGGLE", Map.of("DOCTOR", Access.PROCESS));
        put(m, "REVIEW_GET", Map.of("PATIENT", Access.VIEW, "DOCTOR", Access.VIEW, "ADMIN", Access.VIEW, "OWNER", Access.VIEW));
        put(m, "REVIEW_SAVE", Map.of("PATIENT", Access.PROCESS));
        put(m, "DOWNLOAD_RECORD_FILE", Map.of("DOCTOR", Access.VIEW, "PATIENT", Access.VIEW));
        put(m, "DOWNLOAD_REPORT_FILE", Map.of("OWNER", Access.VIEW, "ADMIN", Access.VIEW, "OPS_MANAGER", Access.VIEW));
        putAll(m, "UPLOAD_CLINIC_FILE", Access.PROCESS);

        put(m, "SCHEDULE_LIST", Map.of(
                "OWNER", Access.VIEW, "HR_MANAGER", Access.VIEW, "OPS_MANAGER", Access.VIEW,
                "DOCTOR", Access.VIEW, "STAFF", Access.VIEW, "RECEPTIONIST", Access.VIEW));
        put(m, "SERVICE_LIST", Map.of("DOCTOR", Access.VIEW));
        put(m, "SERVICE_ORDER_CANCEL", Map.of("DOCTOR", Access.PROCESS));
        put(m, "SERVICE_ORDER_COMPLETE", Map.of("DOCTOR", Access.PROCESS));
        put(m, "SERVICE_ORDER_CREATE", Map.of("DOCTOR", Access.PROCESS));
        put(m, "SERVICE_ORDER_PREPARE", Map.of("NURSE", Access.PROCESS));

        put(m, "SHIFT_ASSIGN", Map.of("HR_MANAGER", Access.PROCESS, "STAFF", Access.PROCESS, "RECEPTIONIST", Access.PROCESS));
        put(m, "SHIFT_LOCK", Map.of("OPS_MANAGER", Access.TRANSACT));
        put(m, "SHIFT_REPLACE", Map.of("OPS_MANAGER", Access.TRANSACT));
        put(m, "SHIFT_REPLACEMENT_CANDIDATES", Map.of("OPS_MANAGER", Access.VIEW));
        put(m, "SHIFT_SUPPORT_ASSIGN", Map.of("HR_MANAGER", Access.PROCESS, "STAFF", Access.PROCESS, "RECEPTIONIST", Access.PROCESS));
        put(m, "SHIFT_SUPPORT_CANDIDATES", Map.of("HR_MANAGER", Access.VIEW, "OPS_MANAGER", Access.VIEW, "STAFF", Access.VIEW, "RECEPTIONIST", Access.VIEW));
        put(m, "SHIFT_SUPPORT_LIST", Map.of("HR_MANAGER", Access.VIEW, "OPS_MANAGER", Access.VIEW, "NURSE", Access.VIEW, "STAFF", Access.VIEW, "RECEPTIONIST", Access.VIEW));
        put(m, "SHIFT_SUPPORT_REPLACE", Map.of("OPS_MANAGER", Access.TRANSACT));
        put(m, "SUPPORT_AVAILABILITY_SET", Map.of("NURSE", Access.PROCESS, "STAFF", Access.PROCESS, "RECEPTIONIST", Access.PROCESS));

        put(m, "SYSTEM_HEALTH", Map.of("OWNER", Access.VIEW, "ADMIN", Access.VIEW));
        return m;
    }

    private static void put(Map<String, Map<String, Access>> m, String action, Map<String, Access> grants) {
        m.put(action, grants);
    }

    private static void putAll(Map<String, Map<String, Access>> m, String action, Access access) {
        Map<String, Access> grants = new LinkedHashMap<>();
        for (String role : ROLES) {
            grants.put(role, access);
        }
        m.put(action, grants);
    }
}
