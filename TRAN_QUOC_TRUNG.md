# Trần Quốc Trung

## Nhiệm vụ theo báo cáo

Phân tích chức năng: phân rã module IPO, ma trận CRUD và luồng dữ liệu.

## Phạm vi code đề xuất phụ trách

- Luồng nghiệp vụ và giao thức: `server/src/com/phongkham/server/ClinicProtocol.java`, `ClinicOperations.java`, `ClinicSchedule.java`, `ClinicStaffing.java`, `ClinicExtensions.java`, `ClinicJobs.java`, `ClinicMetrics.java`, `ClinicTransport.java`.
- Điểm khởi động server: `server/src/com/phongkham/server/ServerMain.java`, `server/RunServer.bat`.
- Giao tiếp client/server: `desktop/src/main/java/com/phongkham/desktop/network/TcpClient.java` và `ClinicSocketService.java`.
- Lịch, ca, điều phối, nhân sự, vận hành, vật tư và lương ở client: `desktop/src/main/java/com/phongkham/desktop/ui/panels/ClinicSchedulePanel.java`, `ClinicOperationsPanel.java`, `owner/OwnerStaffSchedulePanel.java`, `admin/AdminShiftsPanel.java`.
- Luồng lịch/ca: `desktop/src/main/java/com/phongkham/desktop/ui/panels/ClinicSchedulePanel.java`, `owner/OwnerStaffSchedulePanel.java`, `admin/AdminShiftsPanel.java`.
- Luồng vận hành, nhân sự, vật tư, lương: `desktop/src/main/java/com/phongkham/desktop/ui/panels/ClinicOperationsPanel.java`.
- Luồng lễ tân và thanh toán tại quầy: `desktop/src/main/java/com/phongkham/desktop/ui/panels/staff/StaffAppointmentsPanel.java`, `StaffCreateBookingPanel.java`, `StaffInvoiceDialog.java`, `StaffQueueTodayPanel.java`.
- Luồng điều dưỡng: `desktop/src/main/java/com/phongkham/desktop/ui/panels/staff/NurseQueuePanel.java`.
- Đối chiếu từng action với quyền, đầu vào/xử lý/đầu ra và trạng thái dữ liệu; phối hợp cùng người phụ trách phân tích yêu cầu để kiểm tra luồng ngoại lệ.

## Dấu vết Git

Commit `c750f77` ghi nhận phần chức năng và luồng dữ liệu do Trần Quốc Trung thực hiện. Phạm vi file được cập nhật theo cấu trúc Desktop hiện có; một số module đã được chuyển đổi hoặc mở rộng sau commit đó.
