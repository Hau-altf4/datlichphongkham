package com.phongkham.server;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Mở rộng xử lý TCP Socket cho các màn hình Admin, Chủ phòng khám, Bác sĩ, Đánh giá và truyền File qua Socket.
 */
final class ClinicExtensions {
    private static final String[] STANDARD_SLOTS = {
            "08:00 - 08:30", "08:30 - 09:00", "09:00 - 09:30", "09:30 - 10:00",
            "10:00 - 10:30", "10:30 - 11:00", "11:00 - 11:30", "11:30 - 12:00",
            "15:00 - 15:30", "15:30 - 16:00", "16:00 - 16:30", "16:30 - 17:00",
            "17:00 - 17:30", "17:30 - 18:00", "18:00 - 18:30", "18:30 - 19:00",
            "19:00 - 19:30", "19:30 - 20:00"
    };

    private ClinicExtensions() {}

    private static String getSetting(String code, String fallback) {
        for (JSONObject row : ServerDatabase.settings) {
            if (code.equals(row.optString("code"))) return row.optString("value", fallback);
        }
        return fallback;
    }

    private static void setSetting(String code, String value) {
        for (JSONObject row : ServerDatabase.settings) {
            if (code.equals(row.optString("code"))) {
                row.put("value", value);
                return;
            }
        }
        ServerDatabase.settings.add(new JSONObject().put("code", code).put("value", value));
    }

    private static JSONObject getJsonObjectSetting(String code) {
        String raw = getSetting(code, "{}");
        try {
            return new JSONObject(raw.isBlank() ? "{}" : raw);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private static JSONArray getJsonArraySetting(String code) {
        String raw = getSetting(code, "[]");
        try {
            return new JSONArray(raw.isBlank() ? "[]" : raw);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    static JSONObject dashboardSummary() {
        List<JSONObject> appts = ServerDatabase.appointmentsList();
        int total = appts.size();
        int completed = 0;
        int cancelled = 0;
        int noshow = 0;
        for (JSONObject a : appts) {
            String st = a.optString("status");
            if ("COMPLETED".equals(st)) completed++;
            else if ("CANCELLED".equals(st)) cancelled++;
            else if ("NOSHOW".equals(st) || "NO_SHOW".equals(st)) noshow++;
        }
        long revenue = 0;
        for (JSONObject p : ServerDatabase.paymentsList()) {
            revenue += p.optLong("amount");
        }
        if (revenue == 0) {
            for (JSONObject inv : ServerDatabase.invoicesList()) {
                if ("PAID".equals(inv.optString("status"))) revenue += inv.optLong("total");
            }
        }
        for (JSONObject adj : ServerDatabase.paymentAdjustments) {
            if ("APPLIED".equals(adj.optString("status"))) revenue -= adj.optLong("amount");
        }
        if (revenue < 0) revenue = 0;

        long consultation = Math.round(revenue * 0.303);
        long medicine = Math.round(revenue * 0.394);
        long procedure = Math.max(0, revenue - consultation - medicine);

        return ClinicProtocol.ok().put("data", new JSONObject()
                .put("totalAppointments", total)
                .put("completedAppointments", completed)
                .put("cancelledAppointments", cancelled)
                .put("noShowAppointments", noshow)
                .put("totalRevenue", revenue)
                .put("consultationRevenue", consultation)
                .put("medicineRevenue", medicine)
                .put("procedureRevenue", procedure)
                .put("doctorCount", ServerDatabase.doctorsList().size())
                .put("userCount", ServerDatabase.usersList().size()));
    }

    static JSONObject getClinicConfig() {
        int maxPerSlot = 3;
        try {
            maxPerSlot = Integer.parseInt(getSetting("maxPatientsPerSlot", "3"));
        } catch (NumberFormatException ignored) {}
        int minHours = ServerDatabase.cancellationHours();
        String clinicName = getSetting("clinicName", "Phòng Khám Tư Nhân Lê Lợi");
        return ClinicProtocol.ok().put("data", new JSONObject()
                .put("maxPatientsPerSlot", maxPerSlot)
                .put("minHoursCancel", minHours)
                .put("clinicName", clinicName));
    }

    static JSONObject setClinicConfig(JSONObject data) {
        int maxPerSlot = data.optInt("maxPatientsPerSlot", -1);
        int minHours = data.optInt("minHoursCancel", -1);
        String clinicName = data.optString("clinicName").trim();
        if (maxPerSlot < 1 || maxPerSlot > 50 || minHours < 0 || minHours > 48 || clinicName.isBlank()) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Thông số cấu hình phòng khám không hợp lệ.");
        }
        setSetting("maxPatientsPerSlot", String.valueOf(maxPerSlot));
        setSetting("cancellationHours", String.valueOf(minHours));
        setSetting("clinicName", clinicName);
        return ClinicProtocol.ok().put("data", new JSONObject()
                .put("maxPatientsPerSlot", maxPerSlot)
                .put("minHoursCancel", minHours)
                .put("clinicName", clinicName));
    }

    static JSONObject saveDoctor(JSONObject data, JSONObject actor) {
        String role = actor.optString("role");
        int doctorId = data.optInt("id");
        if ("DOCTOR".equals(role)) {
            int ownId = ServerDatabase.doctorForUser(actor.optInt("id"));
            if (ownId <= 0 || (doctorId > 0 && doctorId != ownId)) {
                return ClinicProtocol.error("FORBIDDEN", "Bác sĩ chỉ được cập nhật hồ sơ cá nhân.");
            }
            for (JSONObject d : ServerDatabase.doctorsList()) {
                if (d.optInt("id") == ownId) {
                    String days = data.optString("workingDays", d.optString("workingDays")).trim();
                    String bio = data.optString("bio", d.optString("bio")).trim();
                    d.put("workingDays", days).put("bio", bio);
                    return ClinicProtocol.ok().put("data", d).put("objectId", ownId);
                }
            }
            return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy hồ sơ bác sĩ.");
        }

        String fullName = data.optString("fullName").trim();
        int specialtyId = data.optInt("specialtyId");
        String degree = data.optString("degree").trim();
        int exp = data.optInt("experienceYears", 0);
        double fee = data.optDouble("consultationFee", 200000);
        String bio = data.optString("bio").trim();
        String workingDays = data.optString("workingDays", "Thứ 2 - Thứ 7").trim();
        if (fullName.isBlank() || specialtyId <= 0 || !ServerDatabase.hasSpecialty(specialtyId) || fee < 0) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Nhập đầy đủ tên bác sĩ, chuyên khoa và phí khám hợp lệ.");
        }
        String specName = "";
        for (JSONObject sp : ServerDatabase.specialtiesList()) {
            if (sp.optInt("id") == specialtyId) {
                specName = sp.optString("name");
                break;
            }
        }
        if (doctorId > 0) {
            for (JSONObject d : ServerDatabase.doctorsList()) {
                if (d.optInt("id") == doctorId) {
                    d.put("fullName", fullName).put("specialtyId", specialtyId).put("specialtyName", specName)
                            .put("degree", degree).put("experienceYears", exp)
                            .put("consultationFee", fee).put("bio", bio).put("workingDays", workingDays);
                    return ClinicProtocol.ok().put("data", d).put("objectId", doctorId);
                }
            }
            return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy bác sĩ.");
        }

        int newUserId = ServerDatabase.usersList().stream().mapToInt(u -> u.optInt("id")).max().orElse(0) + 1;
        String email = "bs" + newUserId + "@phongkham.test";
        String phone = String.format(Locale.ROOT, "090%07d", newUserId);
        JSONObject newUser = ServerDatabase.createUserEntry(newUserId, fullName, email, phone, "123456", "DOCTOR");
        ServerDatabase.usersList().add(newUser);

        int newDocId = ServerDatabase.doctorsList().stream().mapToInt(d -> d.optInt("id")).max().orElse(0) + 1;
        JSONObject doc = ServerDatabase.createDoctorEntry(newDocId, newUserId, fullName, specialtyId, specName,
                degree.isEmpty() ? "Bác sĩ" : degree, exp, fee, 5.0, bio, workingDays);
        ServerDatabase.doctorsList().add(doc);
        return ClinicProtocol.ok().put("data", doc).put("objectId", newDocId);
    }

    static JSONObject deleteDoctor(int doctorId) {
        if (doctorId <= 0) return ClinicProtocol.error("VALIDATION_ERROR", "Thiếu mã bác sĩ.");
        if (!ClinicStore.deleteDoctorById(doctorId)) {
            return ClinicProtocol.error("CONFLICT", "Không thể xóa bác sĩ đang có lịch hẹn hoặc ca phân công.");
        }
        ServerDatabase.doctorsList().removeIf(d -> d.optInt("id") == doctorId);
        return ClinicProtocol.ok().put("objectId", doctorId);
    }

    static JSONObject saveRoomFlexible(JSONObject data) {
        String code = data.optString("code").trim().toUpperCase(Locale.ROOT);
        String name = data.optString("name").trim();
        String rawType = data.optString("type").trim().toUpperCase(Locale.ROOT);
        String type = Set.of("CLINIC", "PROCEDURE", "SUPPORT").contains(rawType)
                ? rawType
                : (rawType.contains("THỦ THUẬT") || rawType.contains("XÉT NGHIỆM") ? "PROCEDURE" : "CLINIC");
        String rawStatus = data.optString("status", "ACTIVE").trim().toUpperCase(Locale.ROOT);
        String status = Set.of("ACTIVE", "MAINTENANCE", "INACTIVE").contains(rawStatus) ? rawStatus : "ACTIVE";
        int capacity = data.optInt("capacity", 3);
        if (capacity < 1 || capacity > 20) capacity = 3;
        return ClinicCatalog.stageRoom(new JSONObject()
                .put("code", code)
                .put("name", name)
                .put("type", type)
                .put("status", status)
                .put("capacity", capacity));
    }

    static JSONObject deleteRoom(String code) {
        String normalized = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        if (normalized.isEmpty()) return ClinicProtocol.error("VALIDATION_ERROR", "Thiếu mã phòng.");
        if (!ClinicStore.deleteRoomByCode(normalized)) {
            return ClinicProtocol.error("CONFLICT", "Không thể xóa phòng đang được phân ca khám.");
        }
        return ClinicProtocol.ok();
    }

    static JSONObject listAdminShifts(String date) {
        JSONArray rows = new JSONArray();
        for (JSONObject a : ClinicSchedule.assignments) {
            if (date == null || date.isBlank() || date.equals(a.optString("date"))) {
                rows.put(buildShiftRow(a));
            }
        }
        return ClinicProtocol.ok().put("data", rows);
    }

    private static JSONObject buildShiftRow(JSONObject a) {
        int docId = a.optInt("doctorId");
        String doctorName = a.optString("doctorName");
        if (doctorName.isBlank()) {
            for (JSONObject d : ServerDatabase.doctorsList()) {
                if (d.optInt("id") == docId) {
                    doctorName = d.optString("fullName");
                    break;
                }
            }
        }
        String shift = a.optString("shift");
        String start = a.optString("startTime", "AM".equals(shift) ? "07:00" : "14:00");
        String end = a.optString("endTime", "AM".equals(shift) ? "14:00" : "21:00");
        return new JSONObject()
                .put("id", a.optInt("id"))
                .put("maCa", a.optString("shiftCode", "CA-" + a.optInt("id") + "-" + shift))
                .put("ngayLam", a.optString("date"))
                .put("gioBatDau", start)
                .put("gioKetThuc", end)
                .put("maPhong", a.optString("room"))
                .put("tenPhong", a.optString("roomName", a.optString("room")))
                .put("maBacSi", docId)
                .put("tenBacSi", doctorName.isBlank() ? ("BS #" + docId) : doctorName)
                .put("tenYTa", a.optString("nurseName", "ĐD. Phụ trách"))
                .put("trangThai", a.optString("status", "PUBLISHED"));
    }

    static JSONObject saveAdminShift(JSONObject data) {
        String date = data.optString("ngayLam").trim();
        String start = data.optString("gioBatDau", "07:30").trim();
        String end = data.optString("gioKetThuc", "11:30").trim();
        String maPhong = data.optString("maPhong", "P101").trim().toUpperCase(Locale.ROOT);
        String tenPhong = data.optString("tenPhong", maPhong).trim();
        String doctorName = data.optString("tenBacSi").trim();
        String nurseName = data.optString("tenYTa", "ĐD. Phụ trách chung").trim();
        String shiftCode = data.optString("maCa").trim();
        if (date.isBlank() || doctorName.isBlank()) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Nhập ngày làm việc và tên bác sĩ.");
        }
        int doctorId = data.optInt("maBacSi", 0);
        if (doctorId <= 0) {
            for (JSONObject d : ServerDatabase.doctorsList()) {
                if (d.optString("fullName").toLowerCase(Locale.ROOT).contains(doctorName.toLowerCase(Locale.ROOT))) {
                    doctorId = d.optInt("id");
                    break;
                }
            }
            if (doctorId <= 0 && !ServerDatabase.doctorsList().isEmpty()) {
                doctorId = ServerDatabase.doctorsList().get(0).optInt("id");
            }
        }
        String shiftPeriod = (start.compareTo("13:00") < 0) ? "AM" : "PM";
        for (JSONObject a : ClinicSchedule.assignments) {
            if (date.equals(a.optString("date")) && shiftPeriod.equals(a.optString("shift"))
                    && (a.optInt("doctorId") == doctorId || maPhong.equals(a.optString("room")))) {
                return ClinicProtocol.error("CONFLICT", "Bác sĩ hoặc phòng đã có ca trực " + shiftPeriod + " trong ngày " + date);
            }
        }
        int id = ClinicSchedule.assignments.stream().mapToInt(r -> r.optInt("id")).max().orElse(0) + 1;
        JSONObject created = new JSONObject()
                .put("id", id)
                .put("doctorId", doctorId)
                .put("doctorName", doctorName)
                .put("date", date)
                .put("shift", shiftPeriod)
                .put("shiftCode", shiftCode.isEmpty() ? ("CA-" + id) : shiftCode)
                .put("startTime", start)
                .put("endTime", end)
                .put("room", maPhong)
                .put("roomName", tenPhong)
                .put("nurseName", nurseName)
                .put("capacity", 3)
                .put("status", "PUBLISHED");
        ClinicSchedule.assignments.add(created);
        return ClinicProtocol.ok().put("data", buildShiftRow(created)).put("objectId", id);
    }

    static JSONObject deleteAdminShift(int id) {
        if (id <= 0) return ClinicProtocol.error("VALIDATION_ERROR", "Thiếu mã ca.");
        if (!ClinicStore.deleteShiftById(id)) {
            return ClinicProtocol.error("CONFLICT", "Không thể xóa ca đã có lịch hẹn gắn vào.");
        }
        ClinicSchedule.assignments.removeIf(a -> a.optInt("id") == id);
        return ClinicProtocol.ok().put("objectId", id);
    }

    static JSONObject ownerDoctorIncomeList() {
        JSONObject rates = getJsonObjectSetting("doctorCommissions");
        JSONArray rows = new JSONArray();
        double totalPayout = 0;
        double totalRetained = 0;

        for (JSONObject d : ServerDatabase.doctorsList()) {
            int docId = d.optInt("id");
            int count = 0;
            double revenue = 0;
            for (JSONObject a : ServerDatabase.appointmentsList()) {
                if (a.optInt("doctorId") == docId && !"CANCELLED".equals(a.optString("status"))) {
                    count++;
                    double fee = a.optDouble("fee", d.optDouble("consultationFee", 200000));
                    revenue += fee > 0 ? fee : 200000;
                }
            }
            int rate = rates.optInt(String.valueOf(docId), 70);
            double payout = revenue * rate / 100.0;
            double retained = revenue - payout;
            totalPayout += payout;
            totalRetained += retained;

            rows.put(new JSONObject()
                    .put("id", docId)
                    .put("fullName", d.optString("fullName"))
                    .put("degree", d.optString("degree"))
                    .put("specialtyName", d.optString("specialtyName"))
                    .put("consultationFee", d.optDouble("consultationFee"))
                    .put("appointmentCount", count)
                    .put("revenue", revenue)
                    .put("commissionRate", rate)
                    .put("payout", payout));
        }
        return ClinicProtocol.ok()
                .put("data", rows)
                .put("totalPayout", totalPayout)
                .put("totalRetained", totalRetained);
    }

    static JSONObject setDoctorCommission(int doctorId, int rate) {
        if (doctorId <= 0 || rate < 0 || rate > 100) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Tỷ lệ hoa hồng phải từ 0% đến 100%.");
        }
        JSONObject rates = getJsonObjectSetting("doctorCommissions");
        rates.put(String.valueOf(doctorId), rate);
        setSetting("doctorCommissions", rates.toString());
        return ClinicProtocol.ok().put("objectId", doctorId);
    }

    static JSONObject ownerInvoiceList() {
        JSONArray rows = new JSONArray();
        double collected = 0;
        double unpaid = 0;
        for (JSONObject inv : ServerDatabase.invoicesList()) {
            int apptId = inv.optInt("appointmentId");
            JSONObject appt = null;
            for (JSONObject a : ServerDatabase.appointmentsList()) {
                if (a.optInt("id") == apptId) {
                    appt = a;
                    break;
                }
            }
            long total = inv.optLong("total");
            long paid = ServerDatabase.paymentsList().stream()
                    .filter(p -> p.optInt("appointmentId") == apptId)
                    .mapToLong(p -> p.optLong("amount")).sum();
            String status = paid >= total && total > 0 ? "PAID" : "UNPAID";
            if ("PAID".equals(status)) collected += total;
            else unpaid += Math.max(0, total - paid);

            rows.put(new JSONObject()
                    .put("id", apptId)
                    .put("appointmentId", apptId)
                    .put("appointmentCode", appt != null ? appt.optString("appointmentCode") : ("PK-" + apptId))
                    .put("patientId", appt != null ? appt.optInt("patientId") : 0)
                    .put("patientName", appt != null ? appt.optString("patientName") : "Bệnh nhân #" + apptId)
                    .put("consultationFee", inv.optLong("consultationFee"))
                    .put("medicineFee", 0L)
                    .put("testFee", inv.optLong("serviceFee"))
                    .put("totalAmount", total)
                    .put("status", status)
                    .put("paymentMethod", inv.optString("method", "TIỀN MẶT"))
                    .put("createdAt", inv.optString("issuedAt", "")));
        }
        return ClinicProtocol.ok()
                .put("data", rows)
                .put("collected", collected)
                .put("unpaid", unpaid);
    }

    static JSONObject ownerInvoiceCollect(int appointmentId, JSONObject actor) {
        JSONObject inv = null;
        for (JSONObject row : ServerDatabase.invoicesList()) {
            if (row.optInt("appointmentId") == appointmentId) {
                inv = row;
                break;
            }
        }
        if (inv == null) return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy hóa đơn.");
        long total = inv.optLong("total");
        long paid = ServerDatabase.paymentsList().stream()
                .filter(p -> p.optInt("appointmentId") == appointmentId)
                .mapToLong(p -> p.optLong("amount")).sum();
        long outstanding = total - paid;
        if (outstanding <= 0) {
            return ClinicProtocol.error("BUSINESS_RULE", "Hóa đơn đã thanh toán đủ.");
        }
        return ServerDatabase.payInvoice(appointmentId, new JSONObject()
                .put("method", "CASH")
                .put("amount", outstanding)
                .put("reference", "OWNER-CASH-" + appointmentId + "-" + System.currentTimeMillis()), actor);
    }

    static JSONObject ownerStaffSchedule(String date) {
        String targetDate = (date == null || date.isBlank()) ? ServerDatabase.today().toString() : date.trim();
        JSONArray items = new JSONArray();
        int docOnDuty = 0;
        int staffOnDuty = 0;
        int onLeaveCount = 0;

        int roomIdx = 101;
        for (JSONObject doc : ServerDatabase.doctorsList()) {
            int docId = doc.optInt("id");
            boolean onLeave = false;
            String leaveReason = "";
            for (JSONObject av : ClinicSchedule.availability) {
                if (av.optInt("doctorId") == docId && targetDate.equals(av.optString("date")) && !av.optBoolean("available", true)) {
                    onLeave = true;
                    leaveReason = av.optString("reason", "Nghỉ phép");
                }
            }
            String assignedRoom = "Phòng " + (roomIdx++) + " - " + doc.optString("specialtyName");
            for (JSONObject a : ClinicSchedule.assignments) {
                if (a.optInt("doctorId") == docId && targetDate.equals(a.optString("date"))) {
                    assignedRoom = a.optString("room") + " - " + doc.optString("specialtyName");
                    break;
                }
            }
            if (onLeave) onLeaveCount++;
            else docOnDuty++;

            items.put(new JSONObject()
                    .put("role", "BÁC SĨ")
                    .put("name", (doc.optString("degree").isBlank() ? "" : doc.optString("degree") + " ") + doc.optString("fullName"))
                    .put("shiftTime", "Ca Trực: 07:00 - 14:00 & 14:00 - 21:00")
                    .put("room", assignedRoom)
                    .put("phone", "090000000" + docId)
                    .put("note", onLeave ? ("Nghỉ phép: " + leaveReason) : "Khám chữa bệnh chuyên khoa theo phân công")
                    .put("isOnLeave", onLeave));
        }

        for (JSONObject u : ServerDatabase.usersList()) {
            String role = u.optString("role");
            if ("STAFF".equals(role) || "RECEPTIONIST".equals(role) || "NURSE".equals(role)) {
                staffOnDuty++;
                boolean isNurse = "NURSE".equals(role);
                items.put(new JSONObject()
                        .put("role", isNurse ? "ĐIỀU DƯỠNG" : "LỄ TÂN")
                        .put("name", u.optString("fullName"))
                        .put("shiftTime", isNurse ? "Ca Toàn Ngày (08:00 - 17:30)" : "Ca Hành Chính (07:30 - 17:30)")
                        .put("room", isNurse ? "Phòng Đo Sinh Hiệu" : "Quầy Tiếp Nhận")
                        .put("phone", u.optString("phone"))
                        .put("note", isNurse ? "Đo dấu hiệu sinh tồn & hỗ trợ bác sĩ" : "Tiếp đón, điểm danh & điều phối hàng chờ")
                        .put("isOnLeave", false));
            }
        }
        return ClinicProtocol.ok()
                .put("data", items)
                .put("doctorOnDuty", docOnDuty)
                .put("staffOnDuty", staffOnDuty)
                .put("onLeaveCount", onLeaveCount);
    }

    static JSONObject setDoctorLeave(JSONObject data, JSONObject actor) {
        int docId = ServerDatabase.doctorForUser(actor.optInt("id"));
        if (docId <= 0) docId = data.optInt("doctorId");
        String date = data.optString("date").trim();
        String reason = data.optString("reason", "Việc cá nhân").trim();
        boolean available = data.optBoolean("available", false);
        if (docId <= 0 || date.isBlank()) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Thiếu thông tin bác sĩ hoặc ngày nghỉ.");
        }
        for (String shift : new String[]{"AM", "PM"}) {
            JSONObject existing = null;
            for (JSONObject av : ClinicSchedule.availability) {
                if (av.optInt("doctorId") == docId && date.equals(av.optString("date")) && shift.equals(av.optString("shift"))) {
                    existing = av;
                    break;
                }
            }
            if (existing == null) {
                existing = new JSONObject().put("doctorId", docId).put("date", date).put("shift", shift);
                ClinicSchedule.availability.add(existing);
            }
            existing.put("available", available).put("reason", available ? "" : reason);
        }
        return ClinicProtocol.ok().put("objectId", docId);
    }

    static JSONObject getDoctorDaySlots(JSONObject data, JSONObject actor) {
        int docId = ServerDatabase.doctorForUser(actor.optInt("id"));
        if (docId <= 0) docId = data.optInt("doctorId", 1);
        String date = data.optString("date", ServerDatabase.today().toString()).trim();

        boolean onLeave = false;
        for (JSONObject av : ClinicSchedule.availability) {
            if (av.optInt("doctorId") == docId && date.equals(av.optString("date")) && !av.optBoolean("available", true)) {
                onLeave = true;
                break;
            }
        }

        JSONObject overrides = getJsonObjectSetting("doctorSlotOverrides");
        String dayKey = docId + ":" + date;
        JSONObject dayConfig = overrides.optJSONObject(dayKey);
        if (dayConfig == null) dayConfig = new JSONObject();

        JSONArray customSlots = dayConfig.optJSONArray("customSlots");
        List<String> slotTimes = new java.util.ArrayList<>(List.of(STANDARD_SLOTS));
        if (customSlots != null) {
            for (int i = 0; i < customSlots.length(); i++) {
                String cs = customSlots.optString(i);
                if (!cs.isBlank() && !slotTimes.contains(cs)) slotTimes.add(cs);
            }
        }

        JSONObject closedSlots = dayConfig.optJSONObject("closedSlots");
        JSONArray rows = new JSONArray();
        for (String slotTime : slotTimes) {
            int booked = 0;
            for (JSONObject a : ServerDatabase.appointmentsList()) {
                if (a.optInt("doctorId") == docId && date.equals(a.optString("appointmentDate"))
                        && slotTime.equals(a.optString("timeSlot")) && !"CANCELLED".equals(a.optString("status"))) {
                    booked++;
                }
            }
            boolean slotClosed = onLeave || (closedSlots != null && closedSlots.optBoolean(slotTime, false));
            rows.put(new JSONObject()
                    .put("doctorId", docId)
                    .put("date", date)
                    .put("slotTime", slotTime)
                    .put("maxPatients", 3)
                    .put("bookedPatients", booked)
                    .put("available", !slotClosed));
        }

        return ClinicProtocol.ok()
                .put("data", rows)
                .put("doctorId", docId)
                .put("isOnLeave", onLeave);
    }

    static JSONObject toggleDoctorSlot(JSONObject data, JSONObject actor) {
        int docId = ServerDatabase.doctorForUser(actor.optInt("id"));
        if (docId <= 0) docId = data.optInt("doctorId");
        String date = data.optString("date").trim();
        String mode = data.optString("mode", "SLOT").trim().toUpperCase(Locale.ROOT);
        if (docId <= 0 || date.isBlank()) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Thiếu ngày hoặc thông tin bác sĩ.");
        }

        if ("DAY".equals(mode)) {
            boolean open = data.optBoolean("available", true);
            return setDoctorLeave(new JSONObject().put("doctorId", docId).put("date", date)
                    .put("available", open).put("reason", open ? "" : "Bác sĩ tạm đóng ca trong ngày"), actor);
        }

        String slotTime = data.optString("slotTime").trim();
        if (slotTime.isBlank()) return ClinicProtocol.error("VALIDATION_ERROR", "Thiếu khung giờ.");

        JSONObject overrides = getJsonObjectSetting("doctorSlotOverrides");
        String dayKey = docId + ":" + date;
        JSONObject dayConfig = overrides.optJSONObject(dayKey);
        if (dayConfig == null) {
            dayConfig = new JSONObject();
            overrides.put(dayKey, dayConfig);
        }
        if ("ADD_CUSTOM".equals(mode)) {
            JSONArray custom = dayConfig.optJSONArray("customSlots");
            if (custom == null) {
                custom = new JSONArray();
                dayConfig.put("customSlots", custom);
            }
            boolean exists = List.of(STANDARD_SLOTS).contains(slotTime);
            for (int i = 0; i < custom.length(); i++) {
                if (slotTime.equals(custom.optString(i))) exists = true;
            }
            if (!exists) custom.put(slotTime);
        } else {
            boolean available = data.optBoolean("available", true);
            JSONObject closed = dayConfig.optJSONObject("closedSlots");
            if (closed == null) {
                closed = new JSONObject();
                dayConfig.put("closedSlots", closed);
            }
            closed.put(slotTime, !available);
        }
        setSetting("doctorSlotOverrides", overrides.toString());
        return ClinicProtocol.ok().put("objectId", docId);
    }

    static JSONObject getReview(int appointmentId) {
        JSONArray reviews = getJsonArraySetting("doctorReviews");
        for (int i = 0; i < reviews.length(); i++) {
            JSONObject r = reviews.optJSONObject(i);
            if (r != null && r.optInt("appointmentId") == appointmentId) {
                return ClinicProtocol.ok().put("data", r);
            }
        }
        return ClinicProtocol.ok().put("data", JSONObject.NULL);
    }

    static JSONObject saveReview(JSONObject data, JSONObject actor) {
        int appointmentId = data.optInt("appointmentId");
        double rating = data.optDouble("rating", 0);
        String comment = data.optString("comment").trim();
        if (appointmentId <= 0 || rating < 1 || rating > 5) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Vui lòng chọn số sao đánh giá hợp lệ (1-5).");
        }
        JSONObject appt = null;
        for (JSONObject a : ServerDatabase.appointmentsList()) {
            if (a.optInt("id") == appointmentId) {
                appt = a;
                break;
            }
        }
        if (appt == null || appt.optInt("patientId") != ServerDatabase.patientForUser(actor.optInt("id"))) {
            return ClinicProtocol.error("FORBIDDEN", "Bạn không có quyền đánh giá lịch hẹn này.");
        }
        int doctorId = appt.optInt("doctorId");
        JSONArray reviews = getJsonArraySetting("doctorReviews");
        JSONObject target = null;
        for (int i = 0; i < reviews.length(); i++) {
            JSONObject r = reviews.optJSONObject(i);
            if (r != null && r.optInt("appointmentId") == appointmentId) {
                target = r;
                break;
            }
        }
        if (target == null) {
            target = new JSONObject().put("id", reviews.length() + 1).put("appointmentId", appointmentId);
            reviews.put(target);
        }
        target.put("patientId", appt.optInt("patientId"))
                .put("patientName", actor.optString("fullName"))
                .put("doctorId", doctorId)
                .put("rating", rating)
                .put("comment", comment)
                .put("createdAt", Instant.now().toString());
        setSetting("doctorReviews", reviews.toString());

        double sum = 0;
        int cnt = 0;
        for (int i = 0; i < reviews.length(); i++) {
            JSONObject r = reviews.optJSONObject(i);
            if (r != null && r.optInt("doctorId") == doctorId) {
                sum += r.optDouble("rating");
                cnt++;
            }
        }
        if (cnt > 0) {
            for (JSONObject d : ServerDatabase.doctorsList()) {
                if (d.optInt("id") == doctorId) {
                    d.put("rating", Math.round((sum / cnt) * 10.0) / 10.0);
                    break;
                }
            }
        }
        return ClinicProtocol.ok().put("data", target).put("objectId", appointmentId);
    }

    static JSONObject downloadRecordFile(int appointmentId, JSONObject actor) {
        if (!ServerDatabase.canReadRecord(actor, appointmentId)) {
            return ClinicProtocol.error("FORBIDDEN", "Không có quyền tải hồ sơ khám này.");
        }
        JSONObject recordRes = ServerDatabase.getMedicalRecord(appointmentId);
        if (!"SUCCESS".equals(recordRes.optString("status"))) {
            return ClinicProtocol.error("NOT_FOUND", "Chưa có kết quả khám để xuất file.");
        }
        JSONObject appt = null;
        for (JSONObject a : ServerDatabase.appointmentsList()) {
            if (a.optInt("id") == appointmentId) {
                appt = a;
                break;
            }
        }
        JSONObject record = recordRes.optJSONObject("data");
        String code = appt != null ? appt.optString("appointmentCode", "PK-" + appointmentId) : ("PK-" + appointmentId);
        String fileName = ("phieu_kham_" + code + ".txt").replaceAll("[^A-Za-z0-9._-]", "_");

        StringBuilder sb = new StringBuilder();
        sb.append("====================================================\n");
        sb.append("         PHÒNG KHÁM TƯ NHÂN LÊ LỢI\n");
        sb.append("      PHIẾU KẾT QUẢ KHÁM & ĐƠN THUỐC (TCP FILE)\n");
        sb.append("====================================================\n");
        sb.append("Mã khám      : ").append(code).append('\n');
        if (appt != null) {
            sb.append("Bệnh nhân    : ").append(appt.optString("patientName")).append('\n');
            sb.append("Bác sĩ khám  : ").append(appt.optString("doctorName")).append(" (")
                    .append(appt.optString("specialtyName")).append(")\n");
            sb.append("Ngày / Giờ   : ").append(appt.optString("appointmentDate")).append(" | ")
                    .append(appt.optString("timeSlot")).append('\n');
        }
        sb.append("----------------------------------------------------\n");
        sb.append("Triệu chứng  : ").append(record.optString("symptoms")).append('\n');
        sb.append("Chẩn đoán    : ").append(record.optString("diagnosis")).append('\n');
        sb.append("Chỉ định     : ").append(record.optString("tests")).append('\n');
        sb.append("Lời dặn BS   : ").append(record.optString("notes")).append('\n');
        sb.append("Tái khám     : ").append(record.optString("followUpDate")).append('\n');
        sb.append("----------------------------------------------------\n");
        sb.append("ĐƠN THUỐC:\n");
        JSONArray rx = record.optJSONArray("prescription");
        if (rx == null || rx.length() == 0) {
            sb.append("  (Không kê đơn thuốc)\n");
        } else {
            for (int i = 0; i < rx.length(); i++) {
                JSONObject item = rx.optJSONObject(i);
                if (item == null) continue;
                sb.append(String.format(Locale.ROOT, "  %d. %s — SL: %d %s | Liều: %s (%s)%n",
                        i + 1, item.optString("name"), item.optInt("quantity"), item.optString("unit"),
                        item.optString("dosage"), item.optString("instructions")));
            }
        }
        sb.append("====================================================\n");
        String content = sb.toString();
        saveFileCopy(fileName, content.getBytes(StandardCharsets.UTF_8));
        return ClinicProtocol.ok().put("data", new JSONObject()
                .put("fileName", fileName)
                .put("fileContent", content));
    }

    static JSONObject downloadReportFile() {
        JSONObject summary = dashboardSummary().optJSONObject("data");
        String fileName = "bao_cao_phong_kham_" + ServerDatabase.today() + ".csv";
        StringBuilder sb = new StringBuilder();
        sb.append("ChiTieu,GiaTri\n");
        sb.append("TongLichHen,").append(summary.optInt("totalAppointments")).append('\n');
        sb.append("DaHoanTat,").append(summary.optInt("completedAppointments")).append('\n');
        sb.append("DaHuy,").append(summary.optInt("cancelledAppointments")).append('\n');
        sb.append("VangMat,").append(summary.optInt("noShowAppointments")).append('\n');
        sb.append("TongDoanhThuVND,").append(summary.optLong("totalRevenue")).append('\n');
        sb.append("TienKhamVND,").append(summary.optLong("consultationRevenue")).append('\n');
        sb.append("TienThuocVND,").append(summary.optLong("medicineRevenue")).append('\n');
        sb.append("TienThuThuatVND,").append(summary.optLong("procedureRevenue")).append('\n');
        String content = sb.toString();
        saveFileCopy(fileName, content.getBytes(StandardCharsets.UTF_8));
        return ClinicProtocol.ok().put("data", new JSONObject()
                .put("fileName", fileName)
                .put("fileContent", content));
    }

    static JSONObject uploadClinicFile(JSONObject data) {
        String rawName = data.optString("fileName").trim();
        String base64 = data.optString("contentBase64").trim();
        if (rawName.isBlank() || base64.isBlank()) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Thiếu tên file hoặc nội dung tệp gửi lên.");
        }
        String safeName = Path.of(rawName).getFileName().toString().replaceAll("[^A-Za-z0-9._-]", "_");
        if (safeName.isBlank()) safeName = "upload.txt";
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Dữ liệu tệp Base64 không hợp lệ.");
        }
        Path saved = saveFileCopy(safeName, bytes);
        return ClinicProtocol.ok().put("data", new JSONObject()
                .put("fileName", safeName)
                .put("sizeBytes", bytes.length)
                .put("savedPath", saved != null ? saved.toString() : safeName));
    }

    private static Path saveFileCopy(String fileName, byte[] bytes) {
        try {
            Path target = ClinicServerMonitor.serverFilesDirectory().resolve(fileName);
            Files.write(target, bytes);
            return target;
        } catch (IOException e) {
            return null;
        }
    }
}
