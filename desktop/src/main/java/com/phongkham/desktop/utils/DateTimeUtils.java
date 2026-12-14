package com.phongkham.desktop.utils;

import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public final class DateTimeUtils {
    private DateTimeUtils() {}

    public static String getToday() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        return sdf.format(Calendar.getInstance().getTime());
    }

    public static String getTodayDisplay() {
        return formatDate(getToday());
    }

    public static String formatDate(String value) {
        if (value == null || value.isBlank()) return value == null ? "" : value;
        String date = value.length() >= 10 ? value.substring(0, 10) : value;
        try {
            if (date.matches("\\d{4}-\\d{2}-\\d{2}")) {
                return LocalDate.parse(date).format(DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("vi-VN")));
            }
            if (date.matches("\\d{2}/\\d{2}/\\d{4}")) return date;
        } catch (DateTimeParseException ignored) { }
        return value;
    }

    public static String toApiDate(String value) {
        if (value == null || value.isBlank()) return value == null ? "" : value;
        String date = value.trim();
        try {
            if (date.matches("\\d{2}/\\d{2}/\\d{4}")) {
                return LocalDate.parse(date, DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.forLanguageTag("vi-VN"))).toString();
            }
        } catch (DateTimeParseException ignored) { }
        return date;
    }

    public static String formatCurrency(double amount) {
        DecimalFormat formatter = new DecimalFormat("###,###,##0 VNĐ");
        return formatter.format(Math.round(amount));
    }

    public static String formatCurrencyVndSymbol(long amount) {
        return NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN")).format(amount) + " ₫";
    }

    public static String getStatusVietnamese(String status) {
        if (status == null) return "Chờ khám";
        switch (status) {
            case "PENDING":
            case "BOOKED": return "Đã đặt lịch";
            case "CONFIRMED":
            case "WAITING":
            case "ARRIVED": return "Đã tiếp nhận";
            case "EXAMINING":
            case "IN_PROGRESS": return "Đang khám";
            case "COMPLETED": return "Đã khám xong";
            case "CANCELLED": return "Đã hủy";
            case "NOSHOW":
            case "NO_SHOW": return "Vắng mặt";
            case "REFERRED": return "Đã chuyển viện";
            default: return status;
        }
    }

    public static String getRoleVietnamese(String role) {
        if (role == null) return "";
        switch (role) {
            case "PATIENT": return "Bệnh nhân";
            case "DOCTOR": return "Bác sĩ";
            case "STAFF": return "Lễ tân";
            case "NURSE": return "Phụ tá";
            case "ACCOUNTANT": return "Kế toán";
            case "HR_MANAGER": return "Quản lý nhân sự";
            case "OPS_MANAGER": return "Quản lý vận hành";
            case "FACILITY": return "Kỹ thuật CSVC";
            case "ADMIN": return "Quản trị viên";
            case "OWNER": return "Chủ phòng khám";
            default: return role;
        }
    }
}
