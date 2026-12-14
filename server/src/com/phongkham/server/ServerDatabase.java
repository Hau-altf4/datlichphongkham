package com.phongkham.server;

import org.json.*;
import java.time.*;
import java.util.*;

public class ServerDatabase {
    private static final List<JSONObject> users = new ArrayList<>();
    private static final List<JSONObject> patients = new ArrayList<>();
    private static final List<JSONObject> specialties = new ArrayList<>();
    private static final List<JSONObject> doctors = new ArrayList<>();
    private static final List<JSONObject> appointments = new ArrayList<>();
    private static final List<JSONObject> medicalRecords = new ArrayList<>();
    private static final List<JSONObject> invoices = new ArrayList<>();
    private static final List<JSONObject> payments = new ArrayList<>();
    static final List<JSONObject> notifications = new ArrayList<>();
    static final List<JSONObject> referrals = new ArrayList<>();
    static final List<JSONObject> handovers = new ArrayList<>();
    static final List<JSONObject> paymentAdjustments = new ArrayList<>();
    static final List<JSONObject> visitAmendments = new ArrayList<>();
    static final List<JSONObject> followUpContacts = new ArrayList<>();
    static final List<JSONObject> serviceOrders = new ArrayList<>();
    static final List<JSONObject> followUps = new ArrayList<>();
    private static final List<JSONObject> auditLogs = new ArrayList<>();

    public static synchronized void init() {
        ClinicStore.initialize();
        reload();
        boolean production = "production".equalsIgnoreCase(System.getenv("CLINIC_PROFILE"));
        if (!users.isEmpty()) {
            if (production && (findAccount("chuphongkham@gmail.com") != null || findAccount("benhnhan@gmail.com") != null)) {
                throw new IllegalStateException("Môi trường vận hành cần CSDL và tài khoản riêng.");
            }
            return;
        }
        if (production) {
            String email = System.getenv("CLINIC_OWNER_EMAIL");
            String phone = System.getenv("CLINIC_OWNER_PHONE");
            String password = System.getenv("CLINIC_OWNER_PASSWORD");
            if (email == null || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
                    || phone == null || !phone.matches("0[35789][0-9]{8}")
                    || password == null || password.length() < 14 || password.length() > 128) {
                throw new IllegalStateException("Cấu hình tài khoản Chủ phòng khám cho CSDL vận hành mới.");
            }
            users.add(createUser(1, "Chủ phòng khám", email, phone, password, "OWNER")
                    .put("mustChangePassword", true));
            ClinicOperations.seed(users);
            save(0, null, null);
            return;
        }

        // Users Phòng Khám Tư Nhân Lê Lợi - Cơ Xương Khớp (Vai trò: OWNER, ADMIN, DOCTOR, STAFF, PATIENT)
        users.add(createUser(1, "Chủ Phòng Khám Lê Lợi", "chuphongkham@gmail.com", "0900000001", "123456", "OWNER"));
        users.add(createUser(10, "Quản Trị Viên (Admin)", "admin@gmail.com", "0900000010", "123456", "ADMIN"));
        users.add(createUser(2, "BS. CKI Phan Ba Hai Bình", "bacsi@gmail.com", "0900000002", "123456", "DOCTOR"));
        users.add(createUser(3, "ThS. BS Trần Thị Mai", "bsmai@gmail.com", "0900000003", "123456", "DOCTOR"));
        users.add(createUser(4, "PGS. TS Lê Hoàng Quân", "bsquan@gmail.com", "0900000004", "123456", "DOCTOR"));
        users.add(createUser(5, "BS. CKII Nguyễn Văn Hùng", "bshung@gmail.com", "0900000008", "123456", "DOCTOR"));
        users.add(createUser(6, "ThS. BS Phạm Thu Trang", "bstrang@gmail.com", "0900000009", "123456", "DOCTOR"));
        users.add(createUser(7, "Lễ Tân Lê Thị Hương", "letan@gmail.com", "0900000005", "123456", "STAFF"));
        users.add(createUser(8, "Lễ Tân Trần Minh Quân", "letan2@gmail.com", "0900000007", "123456", "STAFF"));
        users.add(createUser(9, "Nguyễn Hữu Hậu", "benhnhan@gmail.com", "0912345678", "123456", "PATIENT"));

        users.add(createUser(11, "Phụ tá thử nghiệm", "dieuduong@phongkham.test", "0900000011", "123456", "NURSE"));

        users.add(createUser(12, "Kế toán thử nghiệm", "ketoan@phongkham.test", "0900000012", "123456", "ACCOUNTANT"));

        users.add(createUser(13, "Bác sĩ thay thế thử nghiệm", "bacsi2@phongkham.test", "0900000013", "123456", "DOCTOR"));
        users.add(createUser(14, "Quản lý vận hành thử nghiệm", "vanhanh@phongkham.test", "0900000014", "123456", "OPS_MANAGER"));
        users.add(createUser(15, "Quản lý nhân sự thử nghiệm", "nhansu@phongkham.test", "0900000015", "123456", "HR_MANAGER"));

        users.add(createUser(16, "Kỹ thuật thử nghiệm", "kythuat@phongkham.test", "0900000016", "123456", "FACILITY"));
        ClinicOperations.seed(users);

        // 7 Dịch vụ chuyên khoa Cơ Xương Khớp chuẩn
        specialties.add(createSpecialty(1, "Khám Tổng Quát Cơ Xương Khớp", "Khám tầm soát hệ vận động, đau nhức xương khớp và cột sống"));
        specialties.add(createSpecialty(2, "Khám & Trị Liệu Cột Sống - Thoát Vị Đĩa Đệm", "Chuyên sâu thoát vị đĩa đệm thắt lưng L4-L5, thoái hóa cột sống"));
        specialties.add(createSpecialty(3, "Khám & Điều Trị Đau Cổ Vai Gáy", "Điều trị đau cổ vai gáy cấp và mãn tính, hội chứng chèn ép rễ"));
        specialties.add(createSpecialty(4, "Khám & Điều Trị Thoái Hóa Khớp", "Điều trị thoái hóa khớp háng, khớp cổ chân, viêm bao gân"));
        specialties.add(createSpecialty(5, "Bệnh Lý Khớp Gối & Tiêm Acid Hyaluronic / Huyết Tương", "Điều trị tràn dịch gối, tiêm chất nhờn sinh học bôi trơn khớp và PRP"));
        specialties.add(createSpecialty(6, "Đo Mật Độ Xương & Điều Trị Loãng Xương", "Tầm soát loãng xương DEXA, phác đồ bổ sung khoáng chất và phòng gãy xương"));
        specialties.add(createSpecialty(7, "Tái Khám Cơ Xương Khớp & Vật Lý Trị Liệu", "Tái khám theo dõi phác đồ, vật lý trị liệu phục hồi chức năng"));

        // 5 Bác sĩ chuyên khoa Cơ Xương Khớp
        doctors.add(createDoctor(1, 2, "BS. CKI Phan Ba Hai Bình", 1, "Khám Tổng Quát Cơ Xương Khớp", "Chuyên Khoa I", 12, 200000, 4.9, "12 năm kinh nghiệm BV Chợ Rẫy, tận tâm và chu đáo", "Thứ 2 - Thứ 7 (08:00 - 20:00)"));
        doctors.add(createDoctor(2, 3, "ThS. BS Trần Thị Mai", 2, "Khám & Trị Liệu Cột Sống - Thoát Vị Đĩa Đệm", "Thạc Sĩ", 9, 350000, 4.9, "Chuyên gia điều trị bảo tồn thoát vị đĩa đệm và cột sống", "Thứ 2 - Thứ 6 (08:00 - 20:00)"));
        doctors.add(createDoctor(3, 4, "PGS. TS Lê Hoàng Quân", 5, "Bệnh Lý Khớp Gối & Tiêm Acid Hyaluronic / Huyết Tương", "PGS. Tiến Sĩ", 20, 400000, 5.0, "Chuyên gia đầu ngành cơ xương khớp & khớp gối kỹ thuật cao", "Thứ 3, 5, 7 (08:00 - 20:00)"));
        doctors.add(createDoctor(4, 5, "BS. CKII Nguyễn Văn Hùng", 3, "Khám & Điều Trị Đau Cổ Vai Gáy", "Chuyên Khoa II", 15, 250000, 4.8, "Chuyên gia giảm đau cơ xương khớp và đau mỏi cổ vai gáy", "Thứ 2, 4, 6, CN (08:00 - 20:00)"));
        doctors.add(createDoctor(5, 6, "ThS. BS Phạm Thu Trang", 6, "Đo Mật Độ Xương & Điều Trị Loãng Xương", "Thạc Sĩ", 8, 300000, 4.9, "Chuyên gia chẩn đoán loãng xương và phục hồi chức năng vận động", "Thứ 2 - Thứ 7 (08:00 - 20:00)"));

        doctors.add(createDoctor(6, 13, "Bác sĩ thay thế thử nghiệm", 1, "Khám Tổng Quát Cơ Xương Khớp",
                "Bác sĩ", 0, 200000, 0, "", "Theo lịch phân công"));
        patients.add(new JSONObject().put("id", 9).put("accountId", 9).put("fullName", "Nguyễn Hữu Hậu")
                .put("phone", "0912345678"));
        ClinicSchedule.seed(today(), doctors);
        ClinicStaffing.seed();
        save(0, null, null);
    }

    static synchronized void reload() {
        ClinicStore.load(users, patients, specialties, doctors, appointments, medicalRecords, invoices, payments, auditLogs);
    }

    static synchronized void save(int accountId, String requestId, String action) {
        try {
            ClinicStore.save(users, patients, specialties, doctors, appointments, medicalRecords, invoices, payments, auditLogs, accountId, requestId, action);
        } catch (IllegalStateException e) {
            reload();
            throw e;
        }
    }

    public static synchronized JSONObject login(String account, String password) {
        if (account.isBlank() || account.length() > 254 || password.isEmpty() || password.length() > 128) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Thông tin đăng nhập không hợp lệ.");
        }
        JSONObject user = findAccount(account);
        if (user == null || user.optBoolean("isLocked", false)
                || !PasswordHash.matches(password, user.optString("passwordHash"))) {
            return ClinicProtocol.error("UNAUTHENTICATED", "Thông tin đăng nhập không hợp lệ hoặc tài khoản đã bị khóa.");
        }
        JSONObject result = ClinicProtocol.ok();
        result.put("user", accountView(user));
        return result;
    }

    static synchronized JSONObject getAccounts(JSONObject actor) {
        JSONArray result = new JSONArray();
        boolean owner = "OWNER".equals(actor.optString("role"));
        for (JSONObject user : users) {
            if (owner || !protectedRole(user.optString("role"))) result.put(accountView(user));
        }
        return ClinicProtocol.ok().put("data", result);
    }

    static synchronized JSONObject setAccountLock(int accountId, boolean locked, JSONObject actor) {
        JSONObject target = findById(users, accountId);
        if (target == null) return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy tài khoản.");
        if (accountId == actor.optInt("id") || ("OWNER".equals(target.optString("role")))
                || (!"OWNER".equals(actor.optString("role")) && protectedRole(target.optString("role")))) {
            return ClinicProtocol.error("FORBIDDEN", "Không có quyền thay đổi trạng thái tài khoản này.");
        }
        boolean previous = target.optBoolean("isLocked");
        target.put("isLocked", locked);
        return ClinicProtocol.ok().put("before", new JSONObject().put("locked", previous))
                .put("after", new JSONObject().put("locked", locked));
    }

    static synchronized JSONObject issueEmployeeAccount(JSONObject data) {
        int id = data.optInt("employeeId");
        JSONObject employee = findById(ClinicOperations.employees, id);
        if (employee == null || employee.optInt("accountId") > 0 || !"ACTIVE".equals(employee.optString("status"))) {
            return ClinicProtocol.error("BUSINESS_RULE", "Cần hồ sơ nhân sự hoạt động và chưa có tài khoản.");
        }
        String role = employee.optString("employeeType");
        if (!Set.of("DOCTOR", "NURSE", "STAFF", "FACILITY", "ACCOUNTANT", "HR_MANAGER", "OPS_MANAGER", "ADMIN").contains(role)) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Vai trò nhân sự chưa được phê duyệt.");
        }
        String email = data.optString("email").trim().toLowerCase(Locale.ROOT);
        String phone = employee.optString("phone");
        String password = data.optString("password");
        if (email.length() > 254 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
                || password.length() < 12 || password.length() > 128) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Nhập email hợp lệ và mật khẩu ban đầu ít nhất 12 ký tự.");
        }
        if (findAccount(email) != null || findAccount(phone) != null) {
            return ClinicProtocol.error("CONFLICT", "Email hoặc SĐT đã được dùng làm tài khoản.");
        }
        int specialtyId = data.optInt("specialtyId");
        JSONObject specialty = findById(specialties, specialtyId);
        if ("DOCTOR".equals(role) && specialty == null) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Chọn chuyên khoa đã cấu hình trước khi cấp tài khoản bác sĩ.");
        }
        int accountId = users.stream().mapToInt(row -> row.optInt("id")).max().orElse(0) + 1;
        String name = employee.optString("fullName");
        JSONObject account = createUser(accountId, name, email, phone, password, role).put("mustChangePassword", true);
        users.add(account);
        employee.put("accountId", accountId);
        if ("DOCTOR".equals(role)) {
            int doctorId = doctors.stream().mapToInt(row -> row.optInt("id")).max().orElse(0) + 1;
            doctors.add(createDoctor(doctorId, accountId, name, specialtyId, specialty.optString("name"),
                    data.optString("degree"), data.optInt("experienceYears"), 200000, 0, "", "Theo lịch phân công"));
        }
        return ClinicProtocol.ok().put("data", accountView(account)).put("objectId", accountId)
                .put("after", new JSONObject().put("role", role).put("employeeId", id));
    }

    static synchronized JSONObject setAccountRole(int accountId, String role, JSONObject actor) {
        JSONObject target = findById(users, accountId);
        if (target == null) return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy tài khoản.");
        String previous = target.optString("role");
        if (accountId == actor.optInt("id") || "OWNER".equals(previous) || "PATIENT".equals(previous)
                || ("DOCTOR".equals(role) && doctorForUser(accountId) < 0)) {
            return ClinicProtocol.error("FORBIDDEN", "Tài khoản này không đủ điều kiện đổi vai trò.");
        }
        if (!Set.of("OWNER", "ADMIN", "HR_MANAGER", "OPS_MANAGER", "DOCTOR", "NURSE", "STAFF", "ACCOUNTANT", "FACILITY").contains(role)) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Vai trò không hợp lệ.");
        }
        target.put("role", role);
        JSONObject employee = ClinicStaffing.byAccount(accountId);
        if (employee != null) employee.put("employeeType", role);
        return ClinicProtocol.ok().put("before", new JSONObject().put("role", previous))
                .put("after", new JSONObject().put("role", role));
    }

    private static boolean protectedRole(String role) {
        return Set.of("OWNER", "ADMIN", "HR_MANAGER", "OPS_MANAGER", "ACCOUNTANT").contains(role);
    }

    static synchronized JSONObject findAccount(String account) {
        for (JSONObject user : users) {
            if (user.optString("email").equalsIgnoreCase(account)
                    || user.optString("phone").equals(account)) return user;
        }
        return null;
    }

    static synchronized JSONObject activeAccount(int accountId) {
        JSONObject user = findById(users, accountId);
        return user == null || user.optBoolean("isLocked", false) ? null : accountView(user);
    }

    static synchronized int doctorForUser(int accountId) {
        for (JSONObject doctor : doctors) {
            if (doctor.optInt("userId") == accountId) return doctor.optInt("id");
        }
        return -1;
    }

    static synchronized boolean canReadRecord(JSONObject actor, int appointmentId) {
        JSONObject appointment = findById(appointments, appointmentId);
        if (appointment == null) return false;
        int accountId = actor.optInt("id");
        String role = actor.optString("role");
        return ("PATIENT".equals(role) && appointment.optInt("patientId") == patientForUser(accountId)
                && Set.of("COMPLETED", "REFERRED").contains(appointment.optString("status")))
                || ("DOCTOR".equals(role) && appointment.optInt("doctorId") == doctorForUser(accountId));
    }

    static synchronized JSONObject register(JSONObject data) {
        String phone = data.optString("phone");
        String email = data.optString("email");
        if (findAccount(phone) != null || (!email.isBlank() && findAccount(email) != null)) {
            return ClinicProtocol.error("CONFLICT", "Số điện thoại hoặc email đã được đăng ký.");
        }
        List<JSONObject> profiles = patientsByPhone(phone);
        if (profiles.size() > 1) {
            return ClinicProtocol.error("CONFLICT", "Số điện thoại dùng chung. Liên hệ lễ tân để xác minh hồ sơ.");
        }
        JSONObject patient = profiles.isEmpty() ? null : profiles.get(0);
        if (patient != null && !normalizedName(patient.optString("fullName")).equals(normalizedName(data.optString("fullName")))) {
            return ClinicProtocol.error("CONFLICT", "Thông tin đăng ký không khớp hồ sơ. Liên hệ lễ tân để xác minh.");
        }

        int newId = users.stream().mapToInt(user -> user.optInt("id")).max().orElse(0) + 1;
        JSONObject user = createUser(newId, data.optString("fullName"), email, phone, data.optString("password"), "PATIENT");
        user.put("address", data.optString("address"));
        user.put("emergencyContactPhone", data.optString("emergencyContactPhone"));
        users.add(user);
        if (patient == null) {
            patient = newPatient(phone, data.optString("fullName"));
            patients.add(patient);
        }
        patient.put("accountId", newId);
        patient.put("address", data.optString("address"));
        patient.put("emergencyContactPhone", data.optString("emergencyContactPhone"));
        JSONObject result = ClinicProtocol.ok();
        result.put("user", accountView(user));
        return result;
    }

    static synchronized int patientForUser(int accountId) {
        return patients.stream().filter(patient -> patient.optInt("accountId") == accountId)
                .mapToInt(patient -> patient.optInt("id")).findFirst().orElse(-1);
    }

    private static List<JSONObject> patientsByPhone(String phone) {
        return patients.stream().filter(p -> phone.equals(p.optString("phone"))).toList();
    }

    private static JSONObject newPatient(String phone, String name) {
        int id = patients.stream().mapToInt(patient -> patient.optInt("id")).max().orElse(0) + 1;
        return new JSONObject().put("id", id).put("phone", phone).put("fullName", name);
    }

    static synchronized JSONObject getPatientProfile(JSONObject actor) {
        JSONObject patient = findById(patients, patientForUser(actor.optInt("id")));
        if (patient == null) return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy hồ sơ.");
        JSONObject view = new JSONObject(patient.toString()).put("email", actor.optString("email"));
        return ClinicProtocol.ok().put("data", view);
    }

    static synchronized JSONObject updatePatientProfile(JSONObject actor, JSONObject data) {
        JSONObject patient = findById(patients, patientForUser(actor.optInt("id")));
        if (patient == null) return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy hồ sơ.");
        String birthday = data.optString("birthDate");
        if (!birthday.isEmpty()) {
            try {
                if (LocalDate.parse(birthday).isAfter(today())) throw new DateTimeException("Ngày sinh trong tương lai");
            } catch (DateTimeException e) {
                return ClinicProtocol.error("VALIDATION_ERROR", "Nhập ngày sinh theo dạng năm-tháng-ngày.");
            }
        }
        for (String field : List.of("birthDate", "gender", "insuranceNumber", "address", "medicalHistory", "allergies")) {
            if (data.optString(field).length() > 1500) {
                return ClinicProtocol.error("VALIDATION_ERROR", "Một trường hồ sơ vượt giới hạn độ dài.");
            }
        }
        for (String field : List.of("birthDate", "gender", "insuranceNumber", "address", "medicalHistory", "allergies")) {
            if (data.has(field)) patient.put(field, data.optString(field).trim());
        }
        return getPatientProfile(actor).put("objectId", patient.optInt("id"));
    }

    static synchronized JSONObject lookupPatient(JSONObject data) {
        String phone = normalizePhone(data.optString("phone"));
        String code = data.optString("patientCode").trim();
        String name = normalizedName(data.optString("fullName").trim());
        String birth = data.optString("birthDate").trim();
        if (phone.isEmpty() && code.isEmpty() && (name.length() < 3 || birth.isBlank())) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Nhập SĐT, mã bệnh nhân hoặc họ tên và ngày sinh.");
        }
        JSONArray matches = new JSONArray();
        for (JSONObject patient : patients) {
            int id = patient.optInt("id");
            String actualCode = "BN-" + id;
            boolean match = (!phone.isEmpty() && phone.equals(patient.optString("phone")))
                    || (!code.isEmpty() && code.equalsIgnoreCase(actualCode))
                    || (name.length() >= 3 && !birth.isEmpty() && birth.equals(patient.optString("birthDate"))
                        && normalizedName(patient.optString("fullName")).contains(name));
            if (!match) continue;
            matches.put(new JSONObject().put("id", id).put("patientCode", actualCode)
                    .put("fullName", patient.optString("fullName")).put("phone", patient.optString("phone"))
                    .put("birthDate", patient.optString("birthDate")).put("hasAccount", patient.optInt("accountId") > 0));
            if (matches.length() == 30) break;
        }
        return ClinicProtocol.ok().put("data", matches);
    }

    private static String normalizedName(String name) {
        return java.text.Normalizer.normalize(name.toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd').replaceAll("\\s+", " ");
    }

    static String normalizePhone(String phone) {
        String value = phone.trim();
        return value.startsWith("+84") ? "0" + value.substring(3) : value;
    }

    static synchronized void changePassword(int accountId, String password) {
        findById(users, accountId).put("passwordHash", PasswordHash.create(password)).put("mustChangePassword", false);
    }

    private static JSONObject accountView(JSONObject user) {
        JSONObject result = new JSONObject();
        for (String field : new String[]{"id", "fullName", "email", "phone", "role", "isLocked"}) {
            result.put(field, user.opt(field));
        }
        result.put("mustChangePassword", user.optBoolean("mustChangePassword"));
        return result;
    }

    private static JSONObject findById(List<JSONObject> records, int id) {
        for (JSONObject record : records) {
            if (record.optInt("id") == id) return record;
        }
        return null;
    }

    static boolean hasSpecialty(int id) { return findById(specialties, id) != null; }

    public static synchronized JSONObject getSpecialties() {
        JSONObject res = new JSONObject();
        res.put("status", "SUCCESS");
        res.put("data", new JSONArray(specialties));
        return res;
    }

    public static synchronized JSONObject getDoctors(String keyword, int specialtyId) {
        JSONObject res = new JSONObject();
        JSONArray arr = new JSONArray();
        String kw = keyword.toLowerCase().trim();

        for (JSONObject d : doctors) {
            boolean matchSpec = (specialtyId <= 0 || d.optInt("specialtyId") == specialtyId);
            boolean matchKw = kw.isEmpty() || d.optString("fullName").toLowerCase().contains(kw) || d.optString("specialtyName").toLowerCase().contains(kw);
            if (matchSpec && matchKw) {
                arr.put(d);
            }
        }
        res.put("status", "SUCCESS");
        res.put("data", arr);
        return res;
    }

    public static synchronized JSONObject getAvailableSlots(int doctorId, String date) {
        JSONObject res = new JSONObject();
        JSONArray arr = new JSONArray();
        if (findById(doctors, doctorId) == null) {
            return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy bác sĩ.");
        }

        for (int i = 0; i < SLOTS.size(); i++) {
            String slotTime = SLOTS.get(i);
            JSONObject shift = ClinicSchedule.bookableAssignment(doctorId, date, slotTime);
            if (shift == null) continue;
            int capacity = shift.optInt("capacity");
            int bookedCount = 0;
            for (JSONObject a : appointments) {
                if (a.optInt("doctorId") == doctorId && a.optString("appointmentDate").equals(date)
                        && a.optString("timeSlot").equals(slotTime) && holdsSlot(a)) {
                    bookedCount++;
                }
            }

            JSONObject slot = new JSONObject();
            slot.put("id", i + 1);
            slot.put("doctorId", doctorId);
            slot.put("slotDate", date);
            slot.put("slotTime", slotTime);
            slot.put("maxPatients", capacity);
            slot.put("bookedPatients", bookedCount);
            slot.put("assignmentId", shift.optInt("id"));
            slot.put("room", shift.optString("room"));
            slot.put("isAvailable", isFuture(date, slotTime) && bookedCount < capacity);
            arr.put(slot);
        }

        res.put("status", "SUCCESS");
        res.put("data", arr);
        return res;
    }

    static synchronized JSONObject bookAppointment(JSONObject data, JSONObject actor) {
        return placeAppointment(data, actor, null);
    }

    static synchronized JSONObject rescheduleAppointment(JSONObject data, JSONObject actor) {
        JSONObject existing = findById(appointments, data.optInt("appointmentId"));
        boolean patient = "PATIENT".equals(actor.optString("role"));
        if (existing == null || (patient && patientForUser(actor.optInt("id")) != existing.optInt("patientId"))) {
            return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy lịch hẹn.");
        }
        LocalDateTime minimum = LocalDateTime.now(clock).plusHours(patient ? cancellationHours() : 0);
        if (!"BOOKED".equals(existing.optString("status"))
                || existing.optInt("queueNumber") != 0
                || !startsAfter(existing.optString("appointmentDate"), existing.optString("timeSlot"), minimum)) {
            return ClinicProtocol.error("BUSINESS_RULE", "Lịch đã tiếp nhận hoặc đã quá hạn đổi.");
        }
        String reason = data.optString("reason").trim();
        if (reason.isEmpty() || reason.length() > 500) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Vui lòng nhập lý do đổi lịch, tối đa 500 ký tự.");
        }
        return placeAppointment(data, actor, existing);
    }

    private static JSONObject placeAppointment(JSONObject data, JSONObject actor, JSONObject existing) {
        boolean isPatient = "PATIENT".equals(actor.optString("role"));
        int patientId = existing != null ? existing.optInt("patientId")
                : (isPatient ? patientForUser(actor.optInt("id")) : data.optInt("patientId"));
        JSONObject patient = findById(patients, patientId);
        boolean newProfile = false;
        if (patient == null && !isPatient && existing == null && patientId == 0) {
            String phone = normalizePhone(data.optString("patientPhone"));
            String name = data.optString("patientName").trim();
            if (phone.matches("0[35789][0-9]{8}") && !name.isEmpty() && name.length() <= 150) {
                String birth = data.optString("patientBirthDate").trim();
                if (!birth.isEmpty()) {
                    try {
                        if (LocalDate.parse(birth).isAfter(today())) throw new DateTimeException("Ngày sinh trong tương lai");
                    } catch (DateTimeException e) {
                        return ClinicProtocol.error("VALIDATION_ERROR", "Ngày sinh phải hợp lệ theo dạng YYYY-MM-DD.");
                    }
                }
                List<JSONObject> profiles = patientsByPhone(phone);
                String verifiedName = normalizedName(name);
                boolean possibleDuplicate = profiles.stream().anyMatch(profile ->
                        normalizedName(profile.optString("fullName")).equals(verifiedName)
                                && (profile.optString("birthDate").isBlank() || profile.optString("birthDate").equals(birth)));
                if (possibleDuplicate || (!profiles.isEmpty() && (birth.isBlank() || !data.optBoolean("sharedPhoneVerified")))) {
                    return ClinicProtocol.error("CONFLICT",
                            "Tra cứu để chọn hồ sơ đã có. Khi xác minh đây là người khác dùng chung SĐT, nhập ngày sinh và xác nhận.");
                }
                patient = newPatient(phone, name);
                if (!birth.isEmpty()) patient.put("birthDate", birth);
                newProfile = true;
                patientId = patient.optInt("id");
            }
        }
        int doctorId = data.optInt("doctorId");
        int requestedAssignment = data.optInt("assignmentId");
        if (data.has("assignmentId")) {
            JSONObject assignment = findById(ClinicSchedule.assignments, requestedAssignment);
            if (assignment == null || (data.has("doctorId") && doctorId != assignment.optInt("doctorId"))) {
                return ClinicProtocol.error("CONFLICT", "Ca khám đã thay đổi. Vui lòng tải lại khung giờ.");
            }
            doctorId = assignment.optInt("doctorId");
        }
        JSONObject doctor = findById(doctors, doctorId);
        String date = data.optString("appointmentDate");
        String slotTime = data.optString("timeSlot");
        String symptoms = existing == null ? data.optString("symptoms").trim() : existing.optString("symptoms");

        if (patient == null || doctor == null || ((requestedAssignment == 0 || data.has("specialtyId"))
                && data.optInt("specialtyId") != doctor.optInt("specialtyId"))) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Bệnh nhân, bác sĩ hoặc chuyên khoa không phù hợp.");
        }
        if (symptoms.isEmpty() || symptoms.length() > 1500 || !SLOTS.contains(slotTime) || !isFuture(date, slotTime)) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Ngày giờ hoặc lý do khám không hợp lệ.");
        }

        JSONArray choices = ClinicStore.services(doctor.optInt("specialtyId"), "CONSULTATION");
        JSONObject service = null;
        int requested = data.optInt("serviceId");
        for (int i = 0; i < choices.length(); i++) {
            JSONObject choice = choices.getJSONObject(i);
            if ((requested == 0 || requested == choice.optInt("id")) && choice.optBoolean("inHouse")) {
                service = choice;
                break;
            }
        }
        if (service == null) return ClinicProtocol.error("BUSINESS_RULE", "Dịch vụ đặt khám không phù hợp chuyên khoa hoặc năng lực.");
        JSONObject assignment = ClinicSchedule.bookableAssignment(doctorId, date, slotTime);
        if (assignment == null) return ClinicProtocol.error("BUSINESS_RULE", "Bác sĩ không có ca khám đã công bố trong giờ này.");
        if (requestedAssignment > 0 && requestedAssignment != assignment.optInt("id")) {
            return ClinicProtocol.error("CONFLICT", "Ca khám đã thay đổi. Vui lòng tải lại khung giờ.");
        }
        int booked = 0;
        for (JSONObject appointment : appointments) {
            if (appointment == existing || !holdsSlot(appointment) || !date.equals(appointment.optString("appointmentDate"))
                    || !slotTime.equals(appointment.optString("timeSlot"))) continue;
            if (appointment.optInt("patientId") == patientId) {
                return ClinicProtocol.error("CONFLICT", "Bệnh nhân đã có lịch cùng giờ.");
            }
            if (appointment.optInt("doctorId") == doctorId) booked++;
        }
        if (booked >= assignment.optInt("capacity")) {
            return ClinicProtocol.error("CONFLICT", "Khung giờ đã hết chỗ.");
        }

        if (existing != null) {
            existing.put("doctorId", doctorId);
            existing.put("doctorName", doctor.optString("fullName"));
            existing.put("specialtyName", doctor.optString("specialtyName"));
            existing.put("fee", service.optLong("fee")).put("serviceId", service.optInt("id")).put("serviceName", service.optString("name"));
            existing.put("appointmentDate", date);
            existing.put("timeSlot", slotTime);
            existing.put("assignmentId", assignment.optInt("id"));
            existing.put("roomCode", assignment.optString("room"));
            existing.put("rescheduleReason", data.optString("reason").trim());
            JSONObject result = appointmentResult(existing);
            result.put("appointmentCode", existing.optString("appointmentCode"));
            notifyAppointmentPatient(existing, "Lịch hẹn đã đổi");
            return result;
        }

        int newId = appointments.stream().mapToInt(a -> a.optInt("id")).max().orElse(0) + 1;
        String code = String.format(Locale.ROOT, "PK-%s-%04d", date.substring(0, 4), newId);
        JSONObject appointment = new JSONObject();
        appointment.put("id", newId);
        appointment.put("appointmentCode", code);
        appointment.put("createdBy", actor.getInt("id"));
        appointment.put("patientId", patientId);
        appointment.put("patientName", patient.optString("fullName"));
        appointment.put("patientPhone", patient.optString("phone"));
        appointment.put("doctorId", doctorId);
        appointment.put("doctorName", doctor.optString("fullName"));
        appointment.put("specialtyName", doctor.optString("specialtyName"));
        appointment.put("appointmentDate", date);
        appointment.put("timeSlot", slotTime);
        appointment.put("assignmentId", assignment.optInt("id"));
        appointment.put("roomCode", assignment.optString("room"));
        appointment.put("symptoms", symptoms);
        String type = data.optString("appointmentType", "Khám theo hẹn");
        if (newProfile && !"Tái khám".equals(type)) type = "Khám không hẹn";
        appointment.put("appointmentType", type);
        if ("Tái khám".equals(type)) {
            JSONObject plan = findById(followUps, data.optInt("followUpPlanId"));
            if (plan == null || plan.optInt("patientId") != patientId || "BOOKED".equals(plan.optString("status"))) {
                return ClinicProtocol.error("BUSINESS_RULE", "Cần chọn kế hoạch tái khám hợp lệ và chưa đặt lịch.");
            }
            appointment.put("followUpPlanId", plan.optInt("id"));
            plan.put("status", "BOOKED");
        }
        appointment.put("fee", service.optLong("fee")).put("serviceId", service.optInt("id")).put("serviceName", service.optString("name"));
        appointment.put("status", "BOOKED");
        appointment.put("queueNumber", 0);
        appointment.put("isPaid", false);
        appointment.put("createdAt", Instant.now().toString());
        if (newProfile) patients.add(patient);
        appointments.add(appointment);
        notifyAppointmentPatient(appointment, "Lịch hẹn đã được tạo");

        JSONObject result = appointmentResult(appointment);
        result.put("appointmentCode", code);
        return result;
    }

    private static final ZoneId CLINIC_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    static Clock clock = Clock.system(CLINIC_ZONE);
    private static final List<String> SLOTS = ClinicSchedule.slots();

    static LocalDate today() { return LocalDate.now(clock); }

    private static boolean isFuture(String date, String slot) {
        return startsAfter(date, slot, LocalDateTime.now(clock));
    }

    private static boolean startsAfter(String date, String slot, LocalDateTime minimum) {
        try {
            return LocalDate.parse(date).atTime(LocalTime.parse(slot.substring(0, 5))).isAfter(minimum);
        } catch (DateTimeException | IndexOutOfBoundsException e) {
            return false;
        }
    }

    private static boolean holdsSlot(JSONObject appointment) {
        return !Set.of("CANCELLED", "NO_SHOW").contains(appointment.optString("status"));
    }

    static long bookingsAffectedByAsset(String room) {
        String day = today().toString();
        return appointments.stream()
                .filter(visit -> room.equals(visit.optString("roomCode")))
                .filter(visit -> visit.optString("appointmentDate").compareTo(day) >= 0)
                .filter(visit -> Set.of("BOOKED", "ARRIVED", "IN_PROGRESS").contains(visit.optString("status")))
                .count();
    }

    static void notifyOperationsOfAsset(JSONObject asset, long affected) {
        for (JSONObject user : users) {
            if ("OPS_MANAGER".equals(user.optString("role"))) {
                notifyAccount(user.optInt("id"), "Tài sản cần được kiểm tra", asset.optString("name")
                        + " · " + asset.optString("room") + " · Lịch có thể bị ảnh hưởng: " + affected);
            }
        }
    }

    static void notifyAssetMaintenance(JSONObject asset, String due) {
        for (JSONObject user : users) {
            if (Set.of("FACILITY", "OPS_MANAGER").contains(user.optString("role"))) {
                notifyAccount(user.optInt("id"), "Đến hạn kiểm tra bảo trì", asset.optString("name")
                        + " · " + asset.optString("room") + " · " + due);
            }
        }
    }

    private static JSONObject appointmentResult(JSONObject appointment) {
        JSONObject result = ClinicProtocol.ok();
        result.put("appointmentId", appointment.optInt("id"));
        result.put("data", appointment);
        return result;
    }

    static JSONObject appointmentAuditState(int appointmentId) {
        JSONObject appointment = findById(appointments, appointmentId);
        if (appointment == null) return null;
        JSONObject state = new JSONObject();
        for (String field : List.of("status", "doctorId", "serviceId", "assignmentId", "appointmentDate",
                "timeSlot", "queueNumber")) state.put(field, appointment.opt(field));
        return state.put("vitalsRecorded", appointment.has("vitals"));
    }

    static synchronized JSONObject cancelAppointment(int appointmentId, String reason, JSONObject actor) {
        JSONObject appointment = findById(appointments, appointmentId);
        boolean patient = "PATIENT".equals(actor.optString("role"));
        if (appointment == null || (patient && appointment.optInt("patientId") != patientForUser(actor.optInt("id")))) {
            return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy lịch hẹn.");
        }
        if (reason.isBlank() || reason.length() > 500) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Vui lòng nhập lý do hủy, tối đa 500 ký tự.");
        }
        String status = appointment.optString("status");
        LocalDateTime minimum = LocalDateTime.now(clock).plusHours(patient ? cancellationHours() : 0);
        if (!"BOOKED".equals(status) || appointment.optInt("queueNumber") != 0
                || !startsAfter(appointment.optString("appointmentDate"), appointment.optString("timeSlot"), minimum)) {
            return ClinicProtocol.error("BUSINESS_RULE", "Lịch đã tiếp nhận hoặc đã quá hạn hủy.");
        }
        appointment.put("status", "CANCELLED");
        JSONObject followUp = findById(followUps, appointment.optInt("followUpPlanId"));
        if (followUp != null) followUp.put("status", "PLANNED");
        appointment.put("cancelReason", reason.trim());
        notifyAppointmentPatient(appointment, "Lịch hẹn đã hủy");
        return appointmentResult(appointment);
    }

    public static synchronized JSONObject getPatientAppointments(int patientId) {
        JSONObject res = new JSONObject();
        JSONArray arr = new JSONArray();
        for (JSONObject a : appointments) {
            if (a.optInt("patientId") == patientId) {
                arr.put(a);
            }
        }
        res.put("status", "SUCCESS");
        res.put("data", arr);
        return res;
    }

    public static synchronized JSONObject getDoctorAppointments(int doctorId, String date) {
        JSONObject res = new JSONObject();
        JSONArray arr = new JSONArray();
        for (JSONObject a : appointments) {
            if (a.optInt("doctorId") == doctorId && (date == null || date.isEmpty() || a.optString("appointmentDate").equals(date))) {
                arr.put(a);
            }
        }
        res.put("status", "SUCCESS");
        res.put("data", arr);
        return res;
    }

    public static synchronized JSONObject getAllAppointments(String date) {
        JSONObject res = new JSONObject();
        JSONArray arr = new JSONArray();
        for (JSONObject a : appointments) {
            if (date == null || date.isEmpty() || a.optString("appointmentDate").equals(date)) {
                JSONObject receptionView = new JSONObject(a.toString());
                receptionView.remove("symptoms");
                receptionView.remove("vitals");
                arr.put(receptionView);
            }
        }
        res.put("status", "SUCCESS");
        res.put("data", arr);
        return res;
    }

    static synchronized JSONObject updateStatus(int appointmentId, String newStatus) {
        JSONObject appointment = findById(appointments, appointmentId);
        if (appointment == null) {
            return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy lịch hẹn.");
        }
        newStatus = switch (newStatus) {
            case "EXAMINING" -> "IN_PROGRESS";
            case "NOSHOW" -> "NO_SHOW";
            default -> newStatus;
        };
        String oldStatus = appointment.optString("status");
        if (!"ARRIVED".equals(oldStatus) || !Set.of("IN_PROGRESS", "NO_SHOW").contains(newStatus)) {
            return ClinicProtocol.error("BUSINESS_RULE", "Không thể chuyển lịch sang trạng thái yêu cầu.");
        }
        appointment.put("status", newStatus);
        return appointmentResult(appointment);
    }

    static synchronized JSONObject checkInPatient(int appointmentId, String intakeNotes, JSONObject actor) {
        JSONObject appointment = findById(appointments, appointmentId);
        if (appointment == null) {
            return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy lịch hẹn.");
        }

        String today = LocalDate.now(clock).toString();
        if (!today.equals(appointment.optString("appointmentDate"))
                || !"BOOKED".equals(appointment.optString("status"))
                || appointment.optInt("queueNumber") != 0) {
            return ClinicProtocol.error("BUSINESS_RULE", "Chỉ tiếp nhận lịch trong ngày và chưa vào khám.");
        }
        String safeIntakeNotes = intakeNotes == null ? "" : intakeNotes.trim();
        if (safeIntakeNotes.length() > 2000) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Ghi chú phụ tá không được vượt quá 2.000 ký tự.");
        }

        int nextQueue = appointments.stream()
                .filter(a -> today.equals(a.optString("appointmentDate")))
                .mapToInt(a -> a.optInt("queueNumber")).max().orElse(0) + 1;
        appointment.put("queueNumber", nextQueue);
        appointment.put("arrivalTime", Instant.now().toString());
        appointment.put("status", "ARRIVED");
        if (!safeIntakeNotes.isEmpty()) {
            appointment.put("assistantNote", safeIntakeNotes);
            appointment.put("assistantNoteBy", actor.optString("fullName"));
            appointment.put("assistantNoteAt", Instant.now().toString());
        }
        JSONObject result = appointmentResult(appointment);
        result.put("queueNumber", nextQueue);
        return result;
    }

    static synchronized JSONObject saveMedicalRecord(JSONObject data) {
        int appointmentId = data.optInt("appointmentId");
        JSONObject appointment = findById(appointments, appointmentId);
        if (appointment == null || !"IN_PROGRESS".equals(appointment.optString("status"))) {
            return ClinicProtocol.error("BUSINESS_RULE", "Chỉ kết luận khi bệnh nhân đang khám.");
        }
        if (data.optString("diagnosis").isBlank()) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Cần ghi chẩn đoán trước khi kết luận.");
        }
        JSONObject record = new JSONObject();
        for (JSONObject order : serviceOrders) {
            if (order.optInt("appointmentId") == appointmentId && "ORDERED".equals(order.optString("status"))) {
                return ClinicProtocol.error("BUSINESS_RULE", "Chưa xác nhận hoàn tất các dịch vụ đã chỉ định.");
            }
        }
        record.put("appointmentId", appointmentId);
        record.put("patientId", appointment.optInt("patientId"));
        record.put("doctorId", appointment.optInt("doctorId"));
        for (String field : new String[]{"symptoms", "differentialDiagnosis", "diagnosis", "notes", "tests", "followUpDate"}) {
            record.put(field, data.optString(field));
        }
        if (data.optJSONArray("prescription") != null) record.put("prescription", data.optJSONArray("prescription"));
        String followUpDate = data.optString("followUpDate").trim();
        if (!followUpDate.isEmpty()) {
            try {
                if (!LocalDate.parse(followUpDate).isAfter(today())) throw new DateTimeException("Ngày tái khám không hợp lệ");
            } catch (DateTimeException e) {
                return ClinicProtocol.error("VALIDATION_ERROR", "Chọn ngày tái khám trong tương lai theo dạng năm-tháng-ngày.");
            }
            int planId = followUps.size() + 1;
            followUps.add(new JSONObject().put("id", planId).put("originAppointmentId", appointmentId)
                    .put("patientId", appointment.optInt("patientId")).put("dueDate", followUpDate).put("status", "PLANNED"));
            JSONObject patient = findById(patients, appointment.optInt("patientId"));
            notifyAccount(patient.optInt("accountId"), "Có kế hoạch tái khám", followUpDate);
        }
        medicalRecords.add(record);
        appointment.put("status", "COMPLETED");
        return appointmentResult(appointment);
    }

    static synchronized JSONObject replacementCandidates(int assignmentId) {
        JSONObject assignment = findById(ClinicSchedule.assignments, assignmentId);
        if (assignment == null) return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy ca.");
        String day = assignment.optString("date");
        String period = assignment.optString("shift");
        JSONObject previous = findById(doctors, assignment.optInt("doctorId"));
        JSONArray candidates = new JSONArray();
        if (!assignment.optBoolean("locked") && !ClinicSchedule.isAvailable(previous.optInt("id"), day, period)) {
            for (JSONObject doctor : doctors) {
                int id = doctor.optInt("id");
                if (id == previous.optInt("id") || doctor.optInt("specialtyId") != previous.optInt("specialtyId")
                        || activeAccount(doctor.optInt("userId")) == null || !ClinicSchedule.isAvailable(id, day, period)) continue;
                if (ClinicSchedule.assignments.stream().noneMatch(shift -> id == shift.optInt("doctorId")
                        && day.equals(shift.optString("date")) && period.equals(shift.optString("shift")))) {
                    candidates.put(new JSONObject().put("id", id).put("name", doctor.optString("fullName")));
                }
            }
        }
        return ClinicProtocol.ok().put("data", candidates);
    }

    static synchronized JSONObject replaceDoctor(JSONObject data) {
        JSONObject assignment = findById(ClinicSchedule.assignments, data.optInt("assignmentId"));
        JSONObject next = findById(doctors, data.optInt("doctorId"));
        String reason = data.optString("reason").trim();
        if (assignment == null || next == null || reason.isEmpty() || reason.length() > 500) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Chọn ca, bác sĩ thay thế và lý do hợp lệ.");
        }
        String date = assignment.optString("date");
        String shift = assignment.optString("shift");
        int previousId = assignment.optInt("doctorId");
        JSONObject previous = findById(doctors, previousId);
        int nextId = next.optInt("id");
        if (LocalDate.parse(date).isBefore(today()) || previousId == nextId
                || previous.optInt("specialtyId") != next.optInt("specialtyId")
                || ClinicSchedule.isAvailable(previousId, date, shift)
                || !ClinicSchedule.isAvailable(nextId, date, shift) || activeAccount(next.optInt("userId")) == null) {
            return ClinicProtocol.error("BUSINESS_RULE", "Cần bác sĩ đã báo bận và người thay cùng chuyên khoa đang rảnh.");
        }
        for (JSONObject other : ClinicSchedule.assignments) {
            if (nextId == other.optInt("doctorId") && date.equals(other.optString("date")) && shift.equals(other.optString("shift"))) {
                return ClinicProtocol.error("CONFLICT", "Người thay thế đã có ca trong thời gian này.");
            }
        }
        List<JSONObject> affected = new ArrayList<>();
        for (JSONObject appointment : appointments) {
            if (appointment.optInt("assignmentId") != assignment.optInt("id") || !holdsSlot(appointment)) continue;
            if (!"BOOKED".equals(appointment.optString("status"))
                    || appointment.optInt("queueNumber") > 0 || !isFuture(date, appointment.optString("timeSlot"))) {
                return ClinicProtocol.error("BUSINESS_RULE", "Ca có bệnh nhân đã đến hoặc đã qua giờ. Cần xử lý từng lịch.");
            }
            affected.add(appointment);
        }
        if (assignment.optBoolean("locked")) return ClinicProtocol.error("BUSINESS_RULE", "Ca đã khóa.");
        assignment.put("doctorId", nextId);
        for (JSONObject account : users) {
            if ("STAFF".equals(account.optString("role")) && !account.optBoolean("isLocked")) {
                notifyAccount(account.optInt("id"), "Ca khám đổi bác sĩ", date + " · " + shift + " · " + assignment.optString("room"));
            }
        }
        for (JSONObject appointment : affected) {
            appointment.put("doctorId", nextId).put("doctorName", next.optString("fullName"));
            notifyAppointmentPatient(appointment, "Lịch hẹn có bác sĩ thay thế");
        }
        return ClinicProtocol.ok().put("objectId", assignment.optInt("id"))
                .put("before", new JSONObject().put("doctorId", previousId))
                .put("after", new JSONObject().put("doctorId", nextId).put("affected", affected.size()).put("reason", reason));
    }

    static synchronized JSONObject getNotifications(int accountId) {
        JSONArray rows = new JSONArray();
        for (JSONObject notification : notifications) {
            if (notification.optInt("accountId") == accountId) rows.put(notification);
        }
        return ClinicProtocol.ok().put("data", rows);
    }

    static synchronized JSONObject markNotifications(int accountId, int notificationId) {
        for (JSONObject notification : notifications) {
            if (notification.optInt("accountId") == accountId
                    && (notificationId == 0 || notificationId == notification.optInt("id"))) {
                notification.put("isRead", true);
                if (notificationId != 0) return ClinicProtocol.ok();
            }
        }
        return notificationId == 0 ? ClinicProtocol.ok() : ClinicProtocol.error("NOT_FOUND", "Không tìm thấy thông báo.");
    }

    private static void notifyAppointmentPatient(JSONObject appointment, String title) {
        JSONObject patient = findById(patients, appointment.optInt("patientId"));
        if (patient != null) {
            notifyAccount(patient.optInt("accountId"), title, appointment.optString("appointmentCode") + " · "
                    + appointment.optString("appointmentDate") + " · " + appointment.optString("timeSlot"));
        }
    }

    static void notifyAccount(int accountId, String title, String text) {
        JSONObject recipient = findById(users, accountId);
        if (recipient == null || recipient.optBoolean("isLocked")) return;
        int id = notifications.isEmpty() ? 1 : notifications.get(0).optInt("id") + 1;
        notifications.add(0, new JSONObject().put("id", id).put("accountId", accountId)
                .put("title", title).put("content", text).put("type", "APPOINTMENT")
                .put("isRead", false).put("createdAt", Instant.now().toString()));
    }

    static synchronized JSONObject getNurseQueue(int accountId) {
        JSONArray queue = new JSONArray();
        String today = LocalDate.now(clock).toString();
        for (JSONObject appointment : appointments) {
            if (today.equals(appointment.optString("appointmentDate"))
                    && "ARRIVED".equals(appointment.optString("status")) && !appointment.has("vitals")
                    && ClinicStaffing.assignedNurse(appointment.optInt("assignmentId"), accountId)) {
                JSONObject row = new JSONObject(appointment.toString());
                row.remove("symptoms");
                queue.put(row);
            }
        }
        return ClinicProtocol.ok().put("data", queue);
    }

    static synchronized JSONObject saveVitals(JSONObject data, JSONObject actor) {
        JSONObject appointment = findById(appointments, data.optInt("appointmentId"));
        if (appointment == null || !LocalDate.now(clock).toString().equals(appointment.optString("appointmentDate"))
                || !"ARRIVED".equals(appointment.optString("status")) || appointment.has("vitals")
                || !ClinicStaffing.assignedNurse(appointment.optInt("assignmentId"), actor.optInt("id"))) {
            return ClinicProtocol.error("BUSINESS_RULE", "Lịch chưa chờ đo hoặc đã có chỉ số sinh tồn.");
        }
        double height = data.optDouble("height");
        double weight = data.optDouble("weight");
        double temperature = data.optDouble("temperature");
        int heartRate = data.optInt("heartRate");
        int spo2 = data.optInt("spo2");
        String pressure = data.optString("bloodPressure");
        String notes = data.optString("notes");
        if (!(height > 0 && height <= 250 && weight > 0 && weight <= 500
                && temperature >= 25 && temperature <= 50 && heartRate > 0 && heartRate <= 300
                && spo2 > 0 && spo2 <= 100) || !pressure.matches("[1-9][0-9]{1,2}/[1-9][0-9]{1,2}")
                || notes.length() > 1500) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Một hoặc nhiều chỉ số sinh tồn không hợp lệ.");
        }
        String[] pressureParts = pressure.split("/");
        if (Integer.parseInt(pressureParts[0]) <= Integer.parseInt(pressureParts[1])) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Kiểm tra thứ tự tâm thu/tâm trương.");
        }
        appointment.put("vitals", new JSONObject().put("height", height).put("weight", weight)
                .put("temperature", temperature).put("heartRate", heartRate).put("spo2", spo2)
                .put("bloodPressure", pressure).put("notes", notes).put("recordedBy", actor.optInt("id"))
                .put("recordedAt", Instant.now().toString()));
        return ClinicProtocol.ok().put("appointmentId", appointment.optInt("id"));
    }

    static synchronized JSONObject referralView(int appointmentId, JSONObject actor) {
        JSONObject visit = findById(appointments, appointmentId);
        int account = actor.optInt("id");
        if (visit == null || !("PATIENT".equals(actor.optString("role"))
                && visit.optInt("patientId") == patientForUser(account)
                || "DOCTOR".equals(actor.optString("role")) && visit.optInt("doctorId") == doctorForUser(account))) {
            return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy phiếu chuyển viện.");
        }
        for (JSONObject referral : referrals) {
            if (referral.optInt("appointmentId") == appointmentId) {
                return ClinicProtocol.ok().put("data", new JSONObject(referral.toString())
                        .put("patientName", visit.optString("patientName")).put("appointmentCode", visit.optString("appointmentCode")));
            }
        }
        return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy phiếu chuyển viện.");
    }

    static synchronized JSONObject refer(JSONObject data) {
        int appointmentId = data.optInt("appointmentId");
        JSONObject appointment = findById(appointments, appointmentId);
        if (appointment == null || !"IN_PROGRESS".equals(appointment.optString("status"))) {
            return ClinicProtocol.error("BUSINESS_RULE", "Chỉ lập phiếu chuyển viện khi đang khám.");
        }
        String reason = data.optString("reason").trim();
        String destination = data.optString("destination").trim();
        String urgency = data.optString("urgency");
        if (reason.isEmpty() || reason.length() > 1500 || destination.isEmpty() || destination.length() > 250) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Cần ghi lý do và nơi chuyển viện.");
        }
        if (!Set.of("URGENT", "OUTSIDE_CAPACITY").contains(urgency)) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Cần chọn mức độ chuyển viện.");
        }
        String now = Instant.now().toString();
        referrals.add(new JSONObject().put("appointmentId", appointmentId).put("reason", reason)
                .put("destination", destination).put("urgency", urgency).put("createdAt", now));
        medicalRecords.add(new JSONObject().put("appointmentId", appointmentId)
                .put("patientId", appointment.optInt("patientId")).put("doctorId", appointment.optInt("doctorId"))
                .put("status", "REFERRED").put("diagnosis", "Kết luận chuyển viện").put("notes", reason)
                .put("referralDestination", destination).put("referralUrgency", urgency).put("concludedAt", now));
        JSONArray cancelled = new JSONArray();
        for (JSONObject order : serviceOrders) {
            if (order.optInt("appointmentId") == appointmentId && "ORDERED".equals(order.optString("status"))) {
                order.put("status", "CANCELLED").put("cancelReason", "Dừng chỉ định do chuyển viện.")
                        .put("cancelledAt", now);
                cancelled.put(order.optInt("id"));
            }
        }
        appointment.put("status", "REFERRED");
        notifyAppointmentPatient(appointment, "Đã lập phiếu chuyển viện");
        int assignmentId = appointment.optInt("assignmentId");
        JSONObject assignment = findById(ClinicSchedule.assignments, assignmentId);
        if (assignment != null) {
            for (JSONObject user : users) {
                int accountId = user.optInt("id");
                if (ClinicStaffing.assignedNurse(assignmentId, accountId)
                        || ClinicStaffing.assignedReceptionist(assignment.optString("date"), assignment.optString("shift"), accountId)) {
                    notifyAccount(accountId, "Cần hỗ trợ thủ tục chuyển viện", appointment.optString("appointmentCode"));
                }
            }
        }
        return appointmentResult(appointment).put("before", new JSONObject().put("status", "IN_PROGRESS"))
                .put("after", new JSONObject().put("status", "REFERRED").put("cancelledOrderIds", cancelled));
    }

    static synchronized JSONObject servicesForVisit(int visitId) {
        JSONObject visit = findById(appointments, visitId);
        JSONObject doctor = findById(doctors, visit.optInt("doctorId"));
        int specialty = doctor.optInt("specialtyId");
        JSONArray catalog = ClinicStore.services(specialty, "DIAGNOSTIC");
        JSONArray procedures = ClinicStore.services(specialty, "PROCEDURE");
        for (int i = 0; i < procedures.length(); i++) catalog.put(procedures.getJSONObject(i));
        return ClinicProtocol.ok().put("data", catalog);
    }

    static synchronized JSONObject nurseServiceQueue(JSONObject actor) {
        JSONArray queue = new JSONArray();
        for (JSONObject order : serviceOrders) {
            if (!"ORDERED".equals(order.optString("status"))) continue;
            JSONObject visit = findById(appointments, order.optInt("appointmentId"));
            if (visit != null && "IN_PROGRESS".equals(visit.optString("status"))
                    && today().toString().equals(visit.optString("appointmentDate"))
                    && ClinicStaffing.assignedNurse(visit.optInt("assignmentId"), actor.optInt("id"))) {
                queue.put(new JSONObject().put("id", order.optInt("id")).put("appointmentId", visit.optInt("id"))
                        .put("name", order.optString("name") + " · " + visit.optString("appointmentCode"))
                        .put("room", visit.optString("roomCode")).put("externalProvider", order.optString("externalProvider"))
                        .put("prepared", order.optBoolean("prepared")));
            }
        }
        return ClinicProtocol.ok().put("data", queue);
    }

    static synchronized boolean canAssistService(int visitId, JSONObject actor) {
        JSONObject visit = findById(appointments, visitId);
        return visit != null && today().toString().equals(visit.optString("appointmentDate"))
                && ClinicStaffing.assignedNurse(visit.optInt("assignmentId"), actor.optInt("id"));
    }

    static synchronized JSONObject prepareService(int visitId, int orderId, JSONObject actor) {
        JSONObject order = findById(serviceOrders, orderId);
        JSONObject visit = findById(appointments, visitId);
        if (order == null || visit == null || order.optInt("appointmentId") != visitId
                || !"IN_PROGRESS".equals(visit.optString("status")) || !"ORDERED".equals(order.optString("status"))
                || !order.optString("externalProvider").isBlank() || order.optBoolean("prepared")) {
            return ClinicProtocol.error("BUSINESS_RULE", "Chỉ chuẩn bị dịch vụ nội bộ đang chờ thực hiện.");
        }
        if (ClinicStore.roomCapacity(visit.optString("roomCode")) == 0
                || ClinicOperations.assets.stream().anyMatch(asset -> visit.optString("roomCode").equals(asset.optString("room"))
                    && order.optString("name").equalsIgnoreCase(asset.optString("name"))
                    && Set.of("BROKEN", "OUT_OF_STOCK", "MAINTENANCE").contains(asset.optString("status")))) {
            return ClinicProtocol.error("BUSINESS_RULE", "Phòng hoặc thiết bị chưa sẵn sàng.");
        }
        order.put("prepared", true).put("preparedBy", actor.optInt("id")).put("preparedAt", Instant.now().toString());
        return ClinicProtocol.ok().put("objectId", orderId).put("after", new JSONObject().put("prepared", true));
    }

    static synchronized JSONObject cancelService(int visitId, int orderId, String reason) {
        JSONObject order = findById(serviceOrders, orderId);
        if (order == null || order.optInt("appointmentId") != visitId || !"ORDERED".equals(order.optString("status"))) {
            return ClinicProtocol.error("BUSINESS_RULE", "Chỉ hủy chỉ định đang chờ.");
        }
        if (reason.isBlank() || reason.length() > 1000) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Nhập lý do hủy chỉ định.");
        }
        order.put("status", "CANCELLED").put("cancelReason", reason.trim());
        return ClinicProtocol.ok().put("objectId", orderId).put("before", new JSONObject().put("status", "ORDERED"))
                .put("after", new JSONObject().put("status", "CANCELLED"));
    }

    static synchronized JSONObject orderService(int visitId, int serviceId, JSONObject data, JSONObject actor) {
        JSONObject visit = findById(appointments, visitId);
        if (visit == null || !"IN_PROGRESS".equals(visit.optString("status"))) {
            return ClinicProtocol.error("BUSINESS_RULE", "Chỉ chỉ định dịch vụ khi đang khám.");
        }
        JSONArray catalog = servicesForVisit(visitId).getJSONArray("data");
        JSONObject selected = null;
        for (int i = 0; i < catalog.length(); i++) {
            if (catalog.getJSONObject(i).optInt("id") == serviceId) selected = catalog.getJSONObject(i);
        }
        if (selected == null) return ClinicProtocol.error("VALIDATION_ERROR", "Dịch vụ không phù hợp chuyên khoa hoặc năng lực.");
        for (JSONObject order : serviceOrders) {
            if (order.optInt("appointmentId") == visitId && order.optInt("serviceId") == serviceId) {
                return ClinicProtocol.error("CONFLICT", "Dịch vụ đã được chỉ định cho lần khám này.");
            }
        }
        String reason = data.optString("reason").trim();
        String provider = data.optString("externalProvider").trim();
        if (reason.isBlank() || reason.length() > 1000 || provider.length() > 250
                || (!selected.optBoolean("inHouse") && provider.isEmpty())) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Cần lý do chỉ định và nơi thực hiện nếu làm ngoài.");
        }
        if (provider.isEmpty() && ClinicStore.roomCapacity(visit.optString("roomCode")) == 0) {
            return ClinicProtocol.error("BUSINESS_RULE", "Phòng chưa sẵn sàng. Chỉ định nơi thực hiện ngoài phòng khám.");
        }
        int id = serviceOrders.size() + 1;
        JSONObject order = new JSONObject().put("id", id).put("appointmentId", visitId)
                .put("serviceId", serviceId).put("name", selected.optString("name"))
                .put("fee", selected.optLong("fee")).put("inHouse", selected.optBoolean("inHouse"))
                .put("externalProvider", provider).put("reason", reason).put("orderedBy", actor.optInt("id"))
                .put("orderedAt", Instant.now().toString()).put("status", "ORDERED");
        serviceOrders.add(order);
        return ClinicProtocol.ok().put("data", order).put("objectId", id);
    }

    static synchronized JSONObject completeService(int visitId, int orderId, JSONObject data, JSONObject actor) {
        JSONObject visit = findById(appointments, visitId);
        JSONObject order = findById(serviceOrders, orderId);
        if (visit == null || order == null || order.optInt("appointmentId") != visitId) {
            return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy chỉ định.");
        }
        if (!"ORDERED".equals(order.optString("status")) || !"IN_PROGRESS".equals(visit.optString("status"))) {
            return ClinicProtocol.error("BUSINESS_RULE", "Chỉ có thể ghi thực hiện khi đang khám và chỉ định còn mở.");
        }
        String result = data.optString("resultText").trim();
        String provider = data.optString("externalProvider", order.optString("externalProvider")).trim();
        if ("NURSE".equals(actor.optString("role")) && provider.isEmpty() && !order.optBoolean("prepared")) {
            return ClinicProtocol.error("BUSINESS_RULE", "Hãy xác nhận chuẩn bị trước khi ghi kết quả nội bộ.");
        }
        if (result.isBlank() || result.length() > 2000 || provider.length() > 250
                || (!order.optBoolean("inHouse", true) && provider.isBlank())) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Nhập kết quả và nơi thực hiện nếu dịch vụ làm ngoài.");
        }
        order.put("status", "COMPLETED").put("performedAt", Instant.now().toString())
                .put("resultText", result).put("externalProvider", provider)
                .put("performedBy", actor.optInt("id")).put("confirmedBy", actor.optInt("id"));
        return ClinicProtocol.ok().put("data", order).put("objectId", orderId);
    }

    private static JSONArray serviceOrdersForVisit(int visitId) {
        JSONArray rows = new JSONArray();
        for (JSONObject order : serviceOrders) {
            if (order.optInt("appointmentId") == visitId) rows.put(order);
        }
        return rows;
    }

    static synchronized JSONObject getClinicalContext(int appointmentId) {
        JSONObject appointment = findById(appointments, appointmentId);
        JSONObject patient = findById(patients, appointment.optInt("patientId"));
        JSONObject context = new JSONObject();
        context.put("history", patient.optString("medicalHistory"));
        context.put("allergies", patient.optString("allergies"));
        JSONArray previous = new JSONArray();
        for (JSONObject record : medicalRecords) {
            if (record.optInt("patientId") == patient.optInt("id")) {
                if (record.optInt("appointmentId") == appointmentId) context.put("record", record);
                else {
                    JSONObject old = findById(appointments, record.optInt("appointmentId"));
                    previous.put(new JSONObject().put("date", old.optString("appointmentDate"))
                            .put("diagnosis", record.optString("diagnosis")));
                }
            }
        }
        context.put("previous", previous);
        context.put("amendments", amendments(appointmentId));
        context.put("assistantNote", appointment.optString("assistantNote"));
        context.put("assistantNoteBy", appointment.optString("assistantNoteBy"));
        context.put("serviceOrders", serviceOrdersForVisit(appointmentId));
        if (appointment.optJSONObject("vitals") != null) context.put("vitals", appointment.optJSONObject("vitals"));
        return ClinicProtocol.ok().put("data", context);
    }

    public static synchronized JSONObject getMedicalRecord(int appointmentId) {
        JSONObject res = new JSONObject();
        for (JSONObject r : medicalRecords) {
            if (r.optInt("appointmentId") == appointmentId) {
                res.put("status", "SUCCESS");
                res.put("data", new JSONObject(r.toString()).put("amendments", amendments(appointmentId)));
                return res;
            }
        }
        res.put("status", "ERROR");
        res.put("message", "Chưa có hồ sơ khám");
        return res;
    }

    static synchronized JSONObject listFollowUps(JSONObject actor) {
        JSONArray items = new JSONArray();
        boolean patient = "PATIENT".equals(actor.optString("role"));
        int patientId = patientForUser(actor.optInt("id"));
        for (JSONObject plan : followUps) {
            int planPatient = plan.optInt("patientId");
            if (patient && planPatient != patientId) continue;
            JSONObject row = new JSONObject().put("id", plan.optInt("id"))
                    .put("originAppointmentId", plan.optInt("originAppointmentId")).put("dueDate", plan.optString("dueDate"))
                    .put("status", plan.optString("status"));
            if (!patient) {
                JSONObject profile = findById(patients, planPatient);
                JSONObject visit = findById(appointments, plan.optInt("originAppointmentId"));
                JSONArray contacts = new JSONArray();
                for (JSONObject contact : followUpContacts) {
                    if (contact.optInt("planId") == plan.optInt("id")) contacts.put(contact);
                }
                row.put("contacts", contacts).put("contactNote", plan.optString("contactNote"));
                row.put("patientId", planPatient).put("patientName", profile.optString("fullName")).put("patientPhone", profile.optString("phone"))
                        .put("doctorId", visit.optInt("doctorId"));
            }
            items.put(row);
        }
        return ClinicProtocol.ok().put("data", items);
    }

    static synchronized JSONObject logFollowUpContact(int planId, String note, JSONObject actor) {
        JSONObject plan = findById(followUps, planId);
        if (plan == null) return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy kế hoạch tái khám.");
        if (note.isBlank() || note.length() > 1000) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Nhập kết quả liên hệ, tối đa 1.000 ký tự.");
        }
        followUpContacts.add(new JSONObject().put("id", followUpContacts.size() + 1).put("planId", planId)
                .put("accountId", actor.optInt("id")).put("note", note.trim()).put("createdAt", Instant.now().toString()));
        plan.put("contactNote", note.trim()).put("contactAt", Instant.now().toString())
                .put("contactBy", actor.optInt("id"));
        if ("PLANNED".equals(plan.optString("status"))) plan.put("status", "CONTACTED");
        return ClinicProtocol.ok().put("objectId", planId);
    }

    static synchronized JSONObject getHandover() {
        String date = today().toString();
        for (JSONObject handover : handovers) {
            if (date.equals(handover.optString("date"))) return ClinicProtocol.ok().put("data", handover);
        }
        return ClinicProtocol.ok().put("data", handoverSnapshot());
    }

    private static JSONObject handoverSnapshot() {
        String date = today().toString();
        JSONObject summary = new JSONObject().put("date", date).put("status", "DRAFT");
        JSONArray completed = new JSONArray();
        JSONArray inProgress = new JSONArray();
        JSONArray waiting = new JSONArray();
        for (JSONObject visit : appointments) {
            if (!date.equals(visit.optString("appointmentDate"))) continue;
            String status = visit.optString("status");
            JSONObject entry = new JSONObject().put("code", visit.optString("appointmentCode"))
                    .put("time", visit.optString("timeSlot")).put("status", status).put("queue", visit.optInt("queueNumber"));
            switch (status) {
                case "COMPLETED", "REFERRED": completed.put(entry); break;
                case "IN_PROGRESS": inProgress.put(entry); break;
                case "BOOKED", "ARRIVED": waiting.put(entry); break;
                default: break;
            }
        }
        return summary.put("completed", completed).put("inProgress", inProgress).put("waiting", waiting);
    }

    static synchronized JSONObject submitHandover(JSONObject actor, String notes) {
        if (!ClinicStaffing.assignedReceptionist(today().toString(), "AM", actor.optInt("id"))) {
            return ClinicProtocol.error("FORBIDDEN", "Chỉ lễ tân được phân ca sáng có thể lập bàn giao.");
        }
        JSONObject existing = getHandover().optJSONObject("data");
        if (!"DRAFT".equals(existing.optString("status"))) {
            return ClinicProtocol.error("CONFLICT", "Ngày hôm nay đã có biên bản bàn giao.");
        }
        if (LocalTime.now(clock).isBefore(LocalTime.of(14, 0))) {
            return ClinicProtocol.error("BUSINESS_RULE", "Có thể xác nhận bàn giao ca sáng từ 14:00.");
        }
        if (notes.length() > 2000 || (existing.getJSONArray("inProgress").length() > 0 && notes.isBlank())) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Nhập tình trạng các ca đang khám, tối đa 2.000 ký tự.");
        }
        int id = handovers.size() + 1;
        existing.put("id", id).put("status", "PENDING").put("outgoingId", actor.optInt("id"))
                .put("outgoingName", actor.optString("fullName")).put("notes", notes.trim())
                .put("outgoingAt", Instant.now().toString());
        handovers.add(existing);
        return ClinicProtocol.ok().put("data", existing).put("objectId", id);
    }

    static synchronized JSONObject acceptHandover(int id, JSONObject actor) {
        if (!ClinicStaffing.assignedReceptionist(today().toString(), "PM", actor.optInt("id"))) {
            return ClinicProtocol.error("FORBIDDEN", "Chỉ lễ tân được phân ca chiều có thể nhận bàn giao.");
        }
        JSONObject record = findById(handovers, id);
        if (record == null || !today().toString().equals(record.optString("date"))) {
            return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy bàn giao trong ngày.");
        }
        if (!"PENDING".equals(record.optString("status")) || record.optInt("outgoingId") == actor.optInt("id")) {
            return ClinicProtocol.error("BUSINESS_RULE", "Chỉ lễ tân ca nhận khác người giao mới được xác nhận.");
        }
        record.put("status", "ACCEPTED").put("incomingId", actor.optInt("id"))
                .put("incomingName", actor.optString("fullName")).put("incomingAt", Instant.now().toString());
        return ClinicProtocol.ok().put("data", record).put("objectId", id);
    }

    static synchronized JSONObject getSummary(JSONObject filter, JSONObject actor) {
        String from = filter.optString("from").trim();
        String to = filter.optString("to").trim();
        if (!validPeriod(from, to)) return ClinicProtocol.error("VALIDATION_ERROR", "Nhập kỳ báo cáo hợp lệ.");
        boolean owner = "OWNER".equals(actor.optString("role"));
        JSONArray daily = new JSONArray();
        java.util.SortedMap<String, JSONObject> days = new java.util.TreeMap<>();
        int visits = 0;
        int completed = 0;
        for (JSONObject visit : appointments) {
            String date = visit.optString("appointmentDate");
            if (!within(date, from, to)) continue;
            JSONObject day = days.computeIfAbsent(date, key -> new JSONObject().put("date", key));
            boolean examined = "COMPLETED".equals(visit.optString("status"));
            day.put("appointments", day.optInt("appointments") + 1);
            day.put("completed", day.optInt("completed") + (examined ? 1 : 0));
            if ("CANCELLED".equals(visit.optString("status"))) day.put("cancelled", day.optInt("cancelled") + 1);
            visits++;
            if (examined) completed++;
        }
        long revenue = 0;
        if (owner) {
            for (JSONObject payment : payments) {
                String date = clinicDay(payment.optString("paidAt"));
                if (within(date, from, to)) {
                    long amount = payment.optLong("amount");
                    JSONObject day = days.computeIfAbsent(date, key -> new JSONObject().put("date", key));
                    day.put("revenue", day.optLong("revenue") + amount);
                    revenue += amount;
                }
            }
            for (JSONObject adjustment : paymentAdjustments) {
                if (!"APPLIED".equals(adjustment.optString("status"))) continue;
                String date = clinicDay(adjustment.optString("appliedAt"));
                if (!within(date, from, to)) continue;
                JSONObject day = days.computeIfAbsent(date, key -> new JSONObject().put("date", key));
                day.put("revenue", day.optLong("revenue") - adjustment.optLong("amount"));
                revenue -= adjustment.optLong("amount");
            }
        }
        for (JSONObject day : days.values()) daily.put(day);
        long absent = ClinicSchedule.availability.stream().filter(item -> !item.optBoolean("available")
                && within(item.optString("date"), from, to)).count();
        long replacements = auditLogs.stream().filter(item -> Set.of("SHIFT_REPLACE", "SHIFT_SUPPORT_REPLACE")
                .contains(item.optString("action")) && within(clinicDay(item.optString("timestamp")), from, to)).count();
        JSONObject summary = new JSONObject().put("appointments", visits).put("completed", completed)
                .put("daily", daily).put("absences", absent).put("replacements", replacements)
                .put("assetIssues", ClinicOperations.assets.stream().filter(a -> !"AVAILABLE".equals(a.optString("status"))).count())
                .put("pendingProposals", ClinicOperations.proposals.stream().filter(p -> "PENDING".equals(p.optString("status"))).count());
        if (owner) summary.put("revenue", revenue);
        return ClinicProtocol.ok().put("data", summary);
    }

    private static String clinicDay(String timestamp) {
        try {
            return Instant.parse(timestamp).atZone(CLINIC_ZONE).toLocalDate().toString();
        } catch (DateTimeException ex) {
            return timestamp.length() >= 10 ? timestamp.substring(0, 10) : "";
        }
    }

    static synchronized JSONObject getBillingQueue(String date) {
        JSONArray result = new JSONArray();
        for (JSONObject visit : appointments) {
            if ("COMPLETED".equals(visit.optString("status")) && date.equals(visit.optString("appointmentDate"))) {
                JSONObject row = new JSONObject(visit.toString());
                for (String key : List.of("symptoms", "vitals", "patientPhone", "cancelReason")) row.remove(key);
                result.put(row);
            }
        }
        return ClinicProtocol.ok().put("data", result);
    }

    static synchronized JSONObject getInvoice(int visitId) {
        JSONObject visit = findById(appointments, visitId);
        if (visit == null || !"COMPLETED".equals(visit.optString("status"))) {
            return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy lần khám đã hoàn tất.");
        }
        JSONObject invoice = findInvoice(visitId);
        if (invoice != null) {
            return ClinicProtocol.ok().put("data", invoiceView(invoice));
        }
        long fee = visit.optBigDecimal("fee", java.math.BigDecimal.ZERO).longValueExact();
        long services = serviceOrders.stream().filter(order -> order.optInt("appointmentId") == visitId
                && "COMPLETED".equals(order.optString("status")) && order.optString("externalProvider").isEmpty()).mapToLong(order -> order.optLong("fee")).sum();
        return ClinicProtocol.ok().put("data", new JSONObject().put("consultationFee", fee)
                .put("serviceFee", services).put("total", Math.addExact(fee, services))
                .put("outstanding", Math.addExact(fee, services)).put("status", "DRAFT"));
    }

    static synchronized JSONObject createInvoice(int visitId, JSONObject actor) {
        JSONObject visit = findById(appointments, visitId);
        JSONObject preview = getInvoice(visitId);
        if (visit == null || !"SUCCESS".equals(preview.optString("status"))) return preview;
        if (findInvoice(visitId) != null) return ClinicProtocol.error("CONFLICT", "Lần khám đã có hóa đơn.");
        JSONObject invoice = preview.optJSONObject("data");
        invoice.put("appointmentId", visitId).put("status", "ISSUED")
                .put("accountId", actor.optInt("id")).put("issuedAt", Instant.now().toString());
        invoices.add(invoice);
        updateCollectionStatus(invoice);
        return ClinicProtocol.ok().put("data", invoiceView(invoice));
    }

    static synchronized JSONObject payInvoice(int visitId, JSONObject data, JSONObject actor) {
        JSONObject invoice = findInvoice(visitId);
        if (invoice == null || !Set.of("ISSUED", "PARTIAL").contains(invoice.optString("status"))) {
            return ClinicProtocol.error("BUSINESS_RULE", "Hóa đơn chưa lập hoặc đã thanh toán đủ.");
        }
        String method = data.optString("method");
        if (!Set.of("CASH", "TRANSFER", "CARD").contains(method)) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Chọn phương thức thanh toán hợp lệ.");
        }
        String reference = data.optString("reference").trim().toUpperCase(Locale.ROOT);
        if (reference.length() > 80 || ("TRANSFER".equals(method) && (reference.isBlank() || !data.optBoolean("confirmed")))) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Cần xác nhận đã nhận chuyển khoản và nhập mã tham chiếu.");
        }
        if (!reference.isEmpty() && payments.stream().anyMatch(payment -> reference.equals(payment.optString("reference")))) {
            return ClinicProtocol.error("CONFLICT", "Mã tham chiếu đã được ghi nhận.");
        }
        long outstanding = invoice.optLong("total") - collected(visitId);
        long amount = wholeAmount(data, "amount");
        if (amount <= 0 || amount > outstanding) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Số tiền phải dương và không vượt số còn phải thu.");
        }
        int paymentId = payments.stream().mapToInt(payment -> payment.optInt("id")).max().orElse(0) + 1;
        String paidAt = Instant.now().toString();
        JSONObject payment = new JSONObject().put("id", paymentId).put("paymentCode", "PAY-" + paymentId)
                .put("appointmentId", visitId).put("amount", amount).put("reference", reference).put("method", method)
                .put("paidAt", paidAt).put("accountId", actor.optInt("id"));
        payments.add(payment);
        invoice.put("method", method).put("paidAt", paidAt);
        updateCollectionStatus(invoice);
        return ClinicProtocol.ok().put("data", invoiceView(invoice)).put("receipt", payment)
                .put("before", new JSONObject().put("outstanding", outstanding))
                .put("after", new JSONObject().put("outstanding", outstanding - amount).put("paymentCode", payment.optString("paymentCode")));
    }

    private static long wholeAmount(JSONObject data, String field) {
        try {
            return data.optBigDecimal(field, java.math.BigDecimal.ZERO).longValueExact();
        } catch (ArithmeticException e) {
            return 0;
        }
    }

    private static long collected(int visitId) {
        long received = 0;
        for (JSONObject payment : payments) {
            if (payment.optInt("appointmentId") != visitId) continue;
            received += payment.optLong("amount") - refunded(payment.optInt("id"), Set.of("APPLIED"));
        }
        return received;
    }

    private static long refunded(int paymentId, Set<String> statuses) {
        return paymentAdjustments.stream().filter(item -> item.optInt("paymentId") == paymentId
                && statuses.contains(item.optString("status"))).mapToLong(item -> item.optLong("amount")).sum();
    }

    private static void updateCollectionStatus(JSONObject invoice) {
        int visitId = invoice.optInt("appointmentId");
        long received = collected(visitId);
        boolean paid = received == invoice.optLong("total");
        invoice.put("status", paid ? "PAID" : received > 0 ? "PARTIAL" : "ISSUED");
        findById(appointments, visitId).put("isPaid", paid);
    }

    private static JSONObject invoiceView(JSONObject invoice) {
        int visitId = invoice.optInt("appointmentId");
        JSONArray receipts = new JSONArray();
        for (JSONObject payment : payments) {
            if (payment.optInt("appointmentId") == visitId) {
                receipts.put(new JSONObject(payment.toString()).put("refunded", refunded(payment.optInt("id"), Set.of("APPLIED"))));
            }
        }
        long received = collected(visitId);
        return new JSONObject(invoice.toString()).put("items", ClinicStore.invoiceItems(visitId))
                .put("receipts", receipts).put("received", received).put("outstanding", invoice.optLong("total") - received);
    }

    static synchronized JSONObject requestAdjustment(JSONObject data, JSONObject actor) {
        JSONObject payment = findById(payments, data.optInt("paymentId"));
        long amount = wholeAmount(data, "amount");
        String reason = data.optString("reason").trim();
        String evidence = data.optString("evidence").trim();
        if (payment == null) return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy khoản thu.");
        long available = payment.optLong("amount") - refunded(payment.optInt("id"), Set.of("PENDING", "APPROVED", "APPLIED"));
        if (amount <= 0 || amount > available || reason.isBlank() || reason.length() > 1000
                || evidence.isBlank() || evidence.length() > 150) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Nhập số tiền điều chỉnh, lý do và mã chứng từ hợp lệ.");
        }
        JSONObject adjustment = new JSONObject().put("id", paymentAdjustments.size() + 1)
                .put("paymentId", payment.optInt("id")).put("paymentCode", payment.optString("paymentCode"))
                .put("appointmentId", payment.optInt("appointmentId")).put("amount", amount).put("reason", reason)
                .put("evidence", evidence).put("requestedBy", actor.optInt("id"))
                .put("requestedAt", Instant.now().toString()).put("status", "PENDING");
        paymentAdjustments.add(adjustment);
        return changedAdjustment(adjustment, "NEW");
    }

    static synchronized JSONObject reviewAdjustment(JSONObject data, JSONObject actor) {
        JSONObject adjustment = findById(paymentAdjustments, data.optInt("id"));
        if (adjustment == null) return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy đề nghị điều chỉnh.");
        String decision = data.optString("decision");
        String note = data.optString("note").trim();
        if (!"PENDING".equals(adjustment.optString("status")) || actor.optInt("id") == adjustment.optInt("requestedBy")) {
            return ClinicProtocol.error("BUSINESS_RULE", "Đề nghị không chờ duyệt hoặc do chính người duyệt lập.");
        }
        if (!Set.of("APPROVED", "REJECTED").contains(decision) || note.isBlank() || note.length() > 1000) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Chọn quyết định và nhập ghi chú duyệt.");
        }
        adjustment.put("status", decision).put("reviewedBy", actor.optInt("id")).put("reviewNote", note)
                .put("reviewedAt", Instant.now().toString());
        notifyAccount(adjustment.optInt("requestedBy"), "Đề nghị điều chỉnh thanh toán đã được xử lý",
                "Đề nghị #" + adjustment.optInt("id"));
        return changedAdjustment(adjustment, "PENDING");
    }

    static synchronized JSONObject applyAdjustment(JSONObject data, JSONObject actor) {
        JSONObject adjustment = findById(paymentAdjustments, data.optInt("id"));
        if (adjustment == null) return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy đề nghị điều chỉnh.");
        String reference = data.optString("reference").trim();
        if (!"APPROVED".equals(adjustment.optString("status"))) {
            return ClinicProtocol.error("BUSINESS_RULE", "Chỉ ghi nhận hoàn tiền đã được phê duyệt.");
        }
        if (reference.isBlank() || reference.length() > 150) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Nhập mã chứng từ hoàn tiền.");
        }
        if (paymentAdjustments.stream().anyMatch(row -> reference.equalsIgnoreCase(row.optString("refundReference")))) {
            return ClinicProtocol.error("CONFLICT", "Chứng từ hoàn tiền đã được ghi nhận.");
        }
        adjustment.put("status", "APPLIED").put("appliedBy", actor.optInt("id"))
                .put("refundReference", reference).put("appliedAt", Instant.now().toString());
        updateCollectionStatus(findInvoice(adjustment.optInt("appointmentId")));
        return changedAdjustment(adjustment, "APPROVED");
    }

    private static JSONObject changedAdjustment(JSONObject adjustment, String before) {
        return ClinicProtocol.ok().put("data", adjustment).put("objectId", adjustment.optInt("id"))
                .put("before", new JSONObject().put("status", before))
                .put("after", new JSONObject().put("status", adjustment.optString("status")).put("amount", adjustment.optLong("amount")));
    }

    static synchronized JSONObject listAdjustments() {
        return ClinicProtocol.ok().put("data", new JSONArray(paymentAdjustments));
    }

    private static JSONObject findInvoice(int visitId) {
        for (JSONObject invoice : invoices) {
            if (invoice.optInt("appointmentId") == visitId) return invoice;
        }
        return null;
    }

    static synchronized JSONObject getAuditLogs(JSONObject filter) {
        String action = filter.optString("action").trim().toUpperCase(Locale.ROOT);
        String actorFilter = filter.optString("actor").trim().toLowerCase(Locale.ROOT);
        String from = filter.optString("from").trim();
        String to = filter.optString("to").trim();
        if (!validPeriod(from, to)) return ClinicProtocol.error("VALIDATION_ERROR", "Kỳ xem nhật ký không hợp lệ.");
        int page = Math.max(0, Math.min(10000, filter.optInt("page")));
        int remaining = page * 100;
        JSONArray rows = new JSONArray();
        for (JSONObject log : auditLogs) {
            String date = log.optString("timestamp");
            if (date.length() < 10) continue;
            if ((!action.isEmpty() && !log.optString("action").contains(action))
                    || (!actorFilter.isEmpty() && !log.optString("userName").toLowerCase(Locale.ROOT).contains(actorFilter))
                    || (filter.optInt("objectId") > 0 && filter.optInt("objectId") != log.optInt("objectId"))
                    || !within(date.substring(0, 10), from, to)) continue;
            if (remaining > 0) {
                remaining--;
                continue;
            }
            rows.put(log);
            if (rows.length() == 100) break;
        }
        return ClinicProtocol.ok().put("data", rows);
    }

    private static boolean validPeriod(String from, String to) {
        try {
            if (!from.isEmpty()) LocalDate.parse(from);
            if (!to.isEmpty()) LocalDate.parse(to);
            return from.isEmpty() || to.isEmpty() || from.compareTo(to) <= 0;
        } catch (DateTimeException ex) {
            return false;
        }
    }

    private static boolean within(String day, String from, String to) {
        return (from.isEmpty() || day.compareTo(from) >= 0) && (to.isEmpty() || day.compareTo(to) <= 0);
    }

    public static synchronized void logAudit(int userId, String userName, String role, String action, String details) {
        logAudit(userId, userName, role, action, details, "", 0, null, null);
    }

    static synchronized void logAudit(int userId, String userName, String role, String action, String details,
                                      String requestId, int objectId, JSONObject before, JSONObject after) {
        logAudit(userId, userName, role, action, details, requestId, objectId, before, after, "");
    }

    static synchronized void logAudit(int userId, String userName, String role, String action, String details,
                                      String requestId, int objectId, JSONObject before, JSONObject after, String client) {
        JSONObject log = new JSONObject();
        log.put("id", auditLogs.size() + 1);
        log.put("userId", userId);
        log.put("userName", userName);
        log.put("userRole", role);
        log.put("action", action);
        log.put("details", details);
        log.put("requestId", requestId);
        if (!client.isBlank()) log.put("clientInfo", client);
        log.put("objectId", objectId);
        if (before != null) log.put("before", before);
        if (after != null) log.put("after", after);
        log.put("timestamp", Instant.now().toString());
        auditLogs.add(0, log);
    }

    static final List<JSONObject> settings = new ArrayList<>();

    static List<JSONObject> usersList() { return users; }
    static List<JSONObject> specialtiesList() { return specialties; }
    static List<JSONObject> doctorsList() { return doctors; }
    static List<JSONObject> appointmentsList() { return appointments; }
    static List<JSONObject> medicalRecordsList() { return medicalRecords; }
    static List<JSONObject> invoicesList() { return invoices; }
    static List<JSONObject> paymentsList() { return payments; }

    static JSONObject createUserEntry(int id, String name, String email, String phone, String pass, String role) {
        return createUser(id, name, email, phone, pass, role);
    }

    static JSONObject createDoctorEntry(int id, int userId, String name, int specId, String specName,
                                        String deg, int exp, double fee, double rating, String bio, String days) {
        return createDoctor(id, userId, name, specId, specName, deg, exp, fee, rating, bio, days);
    }

    static int cancellationHours() {
        return settings.stream().filter(row -> "cancellationHours".equals(row.optString("code")))
                .mapToInt(row -> row.optInt("value")).findFirst().orElse(2);
    }

    static synchronized JSONObject setCancellationHours(JSONObject data) {
        int hours = data.optInt("hours", -1);
        if (hours < 0 || hours > 48) return ClinicProtocol.error("VALIDATION_ERROR", "Nhập ngưỡng từ 0 đến 48 giờ.");
        int before = cancellationHours();
        for (JSONObject row : settings) {
            if ("cancellationHours".equals(row.optString("code"))) row.put("value", String.valueOf(hours));
        }
        return ClinicProtocol.ok().put("before", new JSONObject().put("hours", before))
                .put("after", new JSONObject().put("hours", hours));
    }

    static synchronized boolean remindFollowUps() {
        boolean changed = false;
        LocalDate date = today();
        for (JSONObject plan : followUps) {
            if (!Set.of("PLANNED", "CONTACTED").contains(plan.optString("status"))) continue;
            LocalDate due = LocalDate.parse(plan.optString("dueDate"));
            if (due.isAfter(date) || plan.optBoolean("dueReminderSent")) continue;
            JSONObject patient = findById(patients, plan.optInt("patientId"));
            if (patient == null) continue;
            notifyAccount(patient.optInt("accountId"), "Đến hạn tái khám", plan.optString("dueDate"));
            for (JSONObject user : users) {
                if (Set.of("STAFF", "RECEPTIONIST").contains(user.optString("role")) && !user.optBoolean("isLocked")) {
                    notifyAccount(user.optInt("id"), "Có kế hoạch tái khám đến hạn", "Kế hoạch #" + plan.optInt("id"));
                }
            }
            plan.put("dueReminderSent", true);
            changed = true;
        }
        return changed;
    }

    static synchronized JSONObject amendVisit(int appointmentId, JSONObject data, JSONObject actor) {
        JSONObject visit = findById(appointments, appointmentId);
        if (visit == null || !"COMPLETED".equals(visit.optString("status"))
                || visit.optInt("doctorId") != doctorForUser(actor.optInt("id"))) {
            return ClinicProtocol.error("NOT_FOUND", "Không tìm thấy hồ sơ đã khóa được phân công.");
        }
        String reason = data.optString("reason").trim();
        String content = data.optString("content").trim();
        if (reason.isBlank() || reason.length() > 500 || content.isBlank() || content.length() > 3000) {
            return ClinicProtocol.error("VALIDATION_ERROR", "Nhập lý do và nội dung bổ sung hợp lệ.");
        }
        JSONObject amendment = new JSONObject().put("id", visitAmendments.size() + 1)
                .put("appointmentId", appointmentId).put("doctorId", visit.optInt("doctorId"))
                .put("reason", reason).put("content", content).put("createdAt", Instant.now().toString());
        visitAmendments.add(amendment);
        return ClinicProtocol.ok().put("objectId", appointmentId)
                .put("after", new JSONObject().put("amendmentId", amendment.optInt("id")));
    }

    private static JSONArray amendments(int appointmentId) {
        JSONArray result = new JSONArray();
        for (JSONObject row : visitAmendments) {
            if (row.optInt("appointmentId") == appointmentId) result.put(row);
        }
        return result;
    }

    private static JSONObject createUser(int id, String name, String email, String phone, String pass, String role) {
        JSONObject u = new JSONObject();
        u.put("id", id);
        u.put("fullName", name);
        u.put("email", email);
        u.put("phone", phone);
        u.put("passwordHash", PasswordHash.create(pass));
        u.put("role", role);
        u.put("isLocked", false);
        return u;
    }

    private static JSONObject createSpecialty(int id, String name, String desc) {
        JSONObject s = new JSONObject();
        s.put("id", id);
        s.put("name", name);
        s.put("description", desc);
        return s;
    }

    private static JSONObject createDoctor(int id, int userId, String name, int specId, String specName, String deg, int exp, double fee, double rating, String bio, String days) {
        JSONObject d = new JSONObject();
        d.put("id", id);
        d.put("userId", userId);
        d.put("fullName", name);
        d.put("specialtyId", specId);
        d.put("specialtyName", specName);
        d.put("degree", deg);
        d.put("experienceYears", exp);
        d.put("consultationFee", fee);
        d.put("rating", rating);
        d.put("bio", bio);
        d.put("workingDays", days);
        return d;
    }
}
