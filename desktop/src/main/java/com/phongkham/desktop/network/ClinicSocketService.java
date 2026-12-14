package com.phongkham.desktop.network;

import com.phongkham.desktop.models.Appointment;
import com.phongkham.desktop.models.AuditLog;
import com.phongkham.desktop.models.ClinicRoom;
import com.phongkham.desktop.models.Doctor;
import com.phongkham.desktop.models.Invoice;
import com.phongkham.desktop.models.NotificationItem;
import com.phongkham.desktop.models.PrescriptionItem;
import com.phongkham.desktop.models.ShiftAssignment;
import com.phongkham.desktop.models.Specialty;
import com.phongkham.desktop.models.TimeSlot;
import com.phongkham.desktop.models.User;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Tầng dịch vụ giao tiếp thuần TCP Socket tới máy chủ phòng khám.
 */
public final class ClinicSocketService {
    private ClinicSocketService() {}

    public interface CatalogCallback<T> {
        void onLoaded(List<T> rows);
        void onError(String message);
    }

    public interface ListCallback {
        void onLoaded(List<Appointment> appointments);
        void onError(String message);
    }

    public static void consultationServices(int specialtyId, CatalogCallback<JSONObject> callback) {
        JSONObject data = new JSONObject();
        data.put("specialtyId", specialtyId);
        TcpClient.sendRequest("GET_CONSULTATION_SERVICES", data, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONArray raw = response.optJSONArray("data");
                List<JSONObject> entries = new ArrayList<>();
                for (int i = 0; raw != null && i < raw.length(); i++) {
                    JSONObject item = raw.optJSONObject(i);
                    if (item != null && item.optBoolean("inHouse")) entries.add(item);
                }
                callback.onLoaded(entries);
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    public static void listDoctors(CatalogCallback<Doctor> callback) {
        listDoctors("", 0, callback);
    }

    public static void listDoctors(String keyword, int specialtyId, CatalogCallback<Doctor> callback) {
        JSONObject filter = new JSONObject();
        if (keyword != null && !keyword.isEmpty()) filter.put("keyword", keyword);
        if (specialtyId > 0) filter.put("specialtyId", specialtyId);
        TcpClient.sendRequest("GET_DOCTORS", filter, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                List<Doctor> doctors = new ArrayList<>();
                JSONArray rows = response.optJSONArray("data");
                for (int i = 0; rows != null && i < rows.length(); i++) {
                    JSONObject row = rows.optJSONObject(i);
                    if (row == null) continue;
                    Doctor doctor = new Doctor(row.optInt("id"), row.optInt("userId"), row.optString("fullName"),
                            row.optInt("specialtyId"), row.optString("specialtyName"), row.optString("degree"),
                            row.optInt("experienceYears"), row.optDouble("consultationFee"), (float) row.optDouble("rating"),
                            row.optString("bio"));
                    doctor.setWorkingDays(row.optString("workingDays"));
                    doctors.add(doctor);
                }
                callback.onLoaded(doctors);
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    public static void listSpecialties(CatalogCallback<Specialty> callback) {
        TcpClient.sendRequest("GET_SPECIALTIES", null, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                List<Specialty> specialties = new ArrayList<>();
                JSONArray rows = response.optJSONArray("data");
                for (int i = 0; rows != null && i < rows.length(); i++) {
                    JSONObject row = rows.optJSONObject(i);
                    if (row == null) continue;
                    Specialty item = new Specialty();
                    item.setId(row.optInt("id"));
                    item.setName(row.optString("name"));
                    item.setDescription(row.optString("description"));
                    specialties.add(item);
                }
                callback.onLoaded(specialties);
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    public static void listAppointments(String action, String date, ListCallback callback) {
        JSONObject data = new JSONObject();
        if (date != null) data.put("date", date);
        TcpClient.sendRequest(action, data, new TcpClient.ResponseCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONArray rows = response.optJSONArray("data");
                List<Appointment> appointments = new ArrayList<>();
                for (int i = 0; rows != null && i < rows.length(); i++) {
                    JSONObject row = rows.optJSONObject(i);
                    if (row != null) appointments.add(readAppointment(row));
                }
                callback.onLoaded(appointments);
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    public static void appointmentAction(String action, int id, String field, String value,
                                         TcpClient.ResponseCallback callback) {
        JSONObject data = new JSONObject();
        data.put("appointmentId", id);
        if (field != null) data.put(field, value);
        TcpClient.sendRequest(action, data, callback);
    }

    public static List<PrescriptionItem> readPrescription(JSONArray rows) {
        List<PrescriptionItem> result = new ArrayList<>();
        for (int i = 0; rows != null && i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row != null) result.add(new PrescriptionItem(row.optString("name"), row.optInt("quantity"),
                    row.optString("unit"), row.optString("dosage"), row.optString("instructions")));
        }
        return result;
    }

    public static List<User> readUsers(JSONArray rows) {
        List<User> list = new ArrayList<>();
        for (int i = 0; rows != null && i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;
            User u = new User();
            u.setId(row.optInt("id"));
            u.setFullName(row.optString("fullName"));
            u.setEmail(row.optString("email"));
            u.setPhone(row.optString("phone"));
            u.setRole(row.optString("role"));
            u.setLocked(row.optBoolean("isLocked"));
            list.add(u);
        }
        return list;
    }

    public static List<AuditLog> readAuditLogs(JSONArray rows) {
        List<AuditLog> list = new ArrayList<>();
        for (int i = 0; rows != null && i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;
            AuditLog log = new AuditLog();
            log.setId(row.optInt("id"));
            log.setUserId(row.optInt("userId"));
            log.setUserName(row.optString("userName"));
            log.setUserRole(row.optString("userRole"));
            log.setAction(row.optString("action"));
            log.setDetails(row.optString("details"));
            log.setTimestamp(row.optString("timestamp"));
            list.add(log);
        }
        return list;
    }

    public static List<ClinicRoom> readRooms(JSONArray rows) {
        List<ClinicRoom> list = new ArrayList<>();
        for (int i = 0; rows != null && i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;
            ClinicRoom room = new ClinicRoom();
            room.setMaPhong(row.optString("code"));
            room.setTenPhong(row.optString("name"));
            room.setLoaiPhong(row.optString("type"));
            room.setTrangThai(row.optString("status"));
            list.add(room);
        }
        return list;
    }

    public static List<ShiftAssignment> readShifts(JSONArray rows) {
        List<ShiftAssignment> list = new ArrayList<>();
        for (int i = 0; rows != null && i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;
            ShiftAssignment s = new ShiftAssignment();
            s.setId(row.optInt("id"));
            s.setMaCa(row.optString("maCa"));
            s.setNgayLam(row.optString("ngayLam"));
            s.setGioBatDau(row.optString("gioBatDau"));
            s.setGioKetThuc(row.optString("gioKetThuc"));
            s.setMaPhong(row.optString("maPhong"));
            s.setTenPhong(row.optString("tenPhong"));
            s.setMaBacSi(row.optInt("maBacSi"));
            s.setTenBacSi(row.optString("tenBacSi"));
            s.setTenYTa(row.optString("tenYTa"));
            s.setTrangThai(row.optString("trangThai"));
            list.add(s);
        }
        return list;
    }

    public static List<Invoice> readInvoices(JSONArray rows) {
        List<Invoice> list = new ArrayList<>();
        for (int i = 0; rows != null && i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;
            Invoice inv = new Invoice();
            inv.setId(row.optInt("id"));
            inv.setAppointmentId(row.optInt("appointmentId"));
            inv.setAppointmentCode(row.optString("appointmentCode"));
            inv.setPatientId(row.optInt("patientId"));
            inv.setPatientName(row.optString("patientName"));
            inv.setConsultationFee(row.optDouble("consultationFee"));
            inv.setMedicineFee(row.optDouble("medicineFee"));
            inv.setTestFee(row.optDouble("testFee"));
            inv.setTotalAmount(row.optDouble("totalAmount"));
            inv.setStatus(row.optString("status"));
            inv.setPaymentMethod(row.optString("paymentMethod"));
            inv.setCreatedAt(row.optString("createdAt"));
            list.add(inv);
        }
        return list;
    }

    public static List<TimeSlot> readTimeSlots(JSONArray rows) {
        List<TimeSlot> list = new ArrayList<>();
        for (int i = 0; rows != null && i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;
            TimeSlot slot = new TimeSlot(
                    row.optInt("id"),
                    row.optInt("doctorId"),
                    row.optInt("assignmentId"),
                    row.optString("date"),
                    row.optString("slotTime"),
                    row.optInt("maxPatients", 3),
                    row.optInt("bookedPatients", 0)
            );
            slot.setAvailable(row.optBoolean("isAvailable", row.optBoolean("available", true)));
            list.add(slot);
        }
        return list;
    }

    public static List<NotificationItem> readNotifications(JSONArray rows) {
        List<NotificationItem> list = new ArrayList<>();
        for (int i = 0; rows != null && i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;
            list.add(new NotificationItem(
                    row.optInt("id"),
                    row.optInt("accountId"),
                    row.optString("title"),
                    row.optString("content"),
                    row.optString("type"),
                    row.optBoolean("isRead"),
                    row.optString("createdAt")
            ));
        }
        return list;
    }

    public static Appointment readAppointment(JSONObject row) {
        Appointment a = new Appointment();
        a.setId(row.optInt("id"));
        a.setAppointmentCode(row.optString("appointmentCode"));
        a.setPatientId(row.optInt("patientId"));
        a.setPatientName(row.optString("patientName"));
        a.setPatientPhone(row.optString("patientPhone"));
        a.setDoctorId(row.optInt("doctorId"));
        a.setDoctorName(row.optString("doctorName"));
        a.setSpecialtyName(row.optString("specialtyName"));
        a.setAppointmentDate(row.optString("appointmentDate"));
        a.setTimeSlot(row.optString("timeSlot"));
        a.setRoomCode(row.optString("roomCode"));
        a.setSymptoms(row.optString("symptoms"));
        a.setStatus(row.optString("status"));
        a.setAppointmentType(row.optString("appointmentType"));
        a.setQueueNumber(row.optInt("queueNumber"));
        a.setCallCount(row.optInt("callCount"));
        a.setArrivalTime(row.optString("arrivalTime"));
        a.setCancelReason(row.optString("cancelReason"));
        a.setFee(row.optDouble("fee", 0));
        a.setPaid(row.optBoolean("isPaid"));
        a.setCreatedAt(row.optString("createdAt"));
        return a;
    }
}
