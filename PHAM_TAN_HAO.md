# Phạm Tấn Hào

## Nhiệm vụ theo báo cáo

Kiểm thử và đảm bảo chất lượng: thiết kế kịch bản kiểm thử, kiểm tra chéo luồng chức năng, đối soát dữ liệu và nghiệm thu.

## Phạm vi code đề xuất phụ trách

- Kiểm thử luồng nghiệp vụ server: `server/src/test/java/com/phongkham/server/ClinicWorkflowTest.java`.
- Kiểm thử client: `desktop/src/test/java/com/phongkham/desktop/DesktopClientTest.java`.
- Công cụ kiểm tra OTP: `server/src/com/phongkham/server/TestOtp.java`.
- Giao diện bệnh nhân: `desktop/src/main/java/com/phongkham/desktop/ui/panels/patient/BookAppointmentPanel.java`, `PatientAppointmentsPanel.java`, `PatientHomePanel.java`, `PatientProfilePanel.java`.
- Giao diện bác sĩ: `desktop/src/main/java/com/phongkham/desktop/ui/panels/doctor/DoctorAppointmentsPanel.java`, `DoctorExamineDialog.java`, `DoctorHomePanel.java`, `DoctorSchedulePanel.java`, `DoctorSlotTogglePanel.java`.
- Lập ma trận ca kiểm thử theo vai trò và luồng chính/ngoại lệ; kiểm tra quyền, tính nhất quán dữ liệu và kết quả trước khi nghiệm thu.

## Dấu vết Git

Commit `08da683` ghi nhận phần kiểm thử và giao diện mẫu do Phạm Tấn Hào thực hiện. Các file test hiện tại có thể đã được cập nhật sau commit này.