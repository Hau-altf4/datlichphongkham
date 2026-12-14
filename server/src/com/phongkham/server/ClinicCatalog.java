package com.phongkham.server;

import org.json.JSONArray;
import org.json.JSONObject;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Set;

final class ClinicCatalog {
    static JSONObject stagedService;
    static JSONObject stagedRoom;

    private ClinicCatalog() {}

    static JSONObject stageService(JSONObject data) {
        int id = data.optInt("id");
        int specialty = data.optInt("specialtyId");
        String code = data.optString("code").trim().toUpperCase(Locale.ROOT);
        String name = data.optString("name").trim();
        String type = data.optString("type").trim().toUpperCase(Locale.ROOT);
        String body = data.optString("bodyRegion").trim();
        long fee;
        try {
            fee = data.optBigDecimal("fee", java.math.BigDecimal.valueOf(-1)).longValueExact();
        } catch (ArithmeticException ex) {
            return invalid();
        }
        if (!code.matches("[A-Z0-9-]{2,32}") || name.isBlank() || name.length() > 150 || body.isBlank() || body.length() > 120
                || fee < 0 || fee > 100_000_000 || !Set.of("CONSULTATION", "DIAGNOSTIC", "PROCEDURE").contains(type)
                || (specialty > 0 && !ServerDatabase.hasSpecialty(specialty))
                || ("CONSULTATION".equals(type) && specialty <= 0)) return invalid();
        JSONArray rows = ClinicStore.catalog();
        JSONObject before = null;
        int max = 0;
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            max = Math.max(max, row.optInt("id"));
            if (id == row.optInt("id")) before = row;
            else if (code.equals(row.optString("code"))) return ClinicProtocol.error("CONFLICT", "Mã dịch vụ đã tồn tại.");
        }
        if (id > 0 && before == null) return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy dịch vụ.");
        boolean active = enabled(data, "active", true);
        boolean inHouse = enabled(data, "inHouse", true);
        JSONObject after = new JSONObject().put("id", id > 0 ? id : max + 1).put("code", code).put("name", name)
                .put("type", type).put("bodyRegion", body).put("fee", fee).put("specialtyId", specialty)
                .put("active", active).put("inHouse", inHouse);
        stagedService = after;
        return changed(before, after);
    }

    static JSONObject stageRoom(JSONObject data) {
        String code = data.optString("code").trim().toUpperCase(Locale.ROOT);
        String name = data.optString("name").trim();
        String type = data.optString("type").trim().toUpperCase(Locale.ROOT);
        String status = data.optString("status").trim().toUpperCase(Locale.ROOT);
        int capacity = data.optInt("capacity", -1);
        if (!code.matches("[A-Z0-9-]{2,20}") || name.isBlank() || name.length() > 120 || capacity < 1 || capacity > 20
                || !Set.of("CLINIC", "PROCEDURE", "SUPPORT").contains(type)
                || !Set.of("ACTIVE", "MAINTENANCE", "INACTIVE").contains(status)) return invalid();
        JSONObject before = null;
        int max = 0;
        JSONArray all = ClinicStore.rooms();
        for (int i = 0; i < all.length(); i++) {
            JSONObject row = all.getJSONObject(i);
            max = Math.max(max, row.optInt("id"));
            if (code.equals(row.optString("code"))) before = row;
        }
        for (JSONObject assignment : ClinicSchedule.assignments) {
            if (code.equals(assignment.optString("room")) && assignment.optString("date").compareTo(ServerDatabase.today().toString()) >= 0
                    && (!"ACTIVE".equals(status) || capacity < assignment.optInt("capacity"))) {
                return ClinicProtocol.error("CONFLICT", "Phòng còn ca công bố. Xử lý lịch trước khi giảm sức chứa hoặc ngừng phòng.");
            }
        }
        JSONObject after = new JSONObject().put("id", before == null ? max + 1 : before.optInt("id"))
                .put("code", code).put("name", name).put("type", type).put("status", status).put("capacity", capacity);
        stagedRoom = after;
        return changed(before, after);
    }

    static void persist(Connection connection) throws SQLException {
        if (stagedService != null) {
            try (var statement = connection.prepareStatement("""
                    INSERT INTO services VALUES (?,?,?,?,?,?,?,?,?)
                    ON CONFLICT(service_id) DO UPDATE SET service_code=excluded.service_code,specialty_id=excluded.specialty_id,
                    name=excluded.name,service_type=excluded.service_type,body_region=excluded.body_region,
                    price=excluded.price,in_house=excluded.in_house,is_active=excluded.is_active
                    """)) {
                JSONObject service = stagedService;
                statement.setInt(1, service.optInt("id"));
                statement.setString(2, service.optString("code"));
                int specialty = service.optInt("specialtyId");
                if (specialty == 0) statement.setNull(3, java.sql.Types.INTEGER);
                else statement.setInt(3, specialty);
                statement.setString(4, service.optString("name"));
                statement.setString(5, service.optString("type"));
                statement.setString(6, service.optString("bodyRegion"));
                statement.setLong(7, service.optLong("fee"));
                statement.setInt(8, service.optBoolean("inHouse") ? 1 : 0);
                statement.setInt(9, service.optBoolean("active") ? 1 : 0);
                statement.executeUpdate();
            }
        }
        if (stagedRoom != null) {
            try (var statement = connection.prepareStatement("""
                    INSERT INTO rooms VALUES (?,?,?,?,?,?)
                    ON CONFLICT(room_id) DO UPDATE SET room_name=excluded.room_name,room_type=excluded.room_type,
                    status=excluded.status,capacity=excluded.capacity
                    """)) {
                JSONObject room = stagedRoom;
                statement.setInt(1, room.optInt("id"));
                statement.setString(2, room.optString("code"));
                statement.setString(3, room.optString("name"));
                statement.setString(4, room.optString("type"));
                statement.setString(5, room.optString("status"));
                statement.setInt(6, room.optInt("capacity"));
                statement.executeUpdate();
            }
        }
    }

    static void clear() {
        stagedRoom = null;
        stagedService = null;
    }

    private static boolean enabled(JSONObject data, String field, boolean fallback) {
        String value = data.optString(field).trim();
        return value.isBlank() ? fallback : Set.of("true", "1").contains(value.toLowerCase(Locale.ROOT));
    }

    private static JSONObject invalid() {
        return ClinicProtocol.error("VALIDATION_ERROR", "Kiểm tra mã, tên, phân loại và giá trị cấu hình.");
    }

    private static JSONObject changed(JSONObject before, JSONObject after) {
        JSONObject result = ClinicProtocol.ok().put("objectId", after.optInt("id")).put("after", after);
        if (before != null) result.put("before", before);
        return result;
    }
}
