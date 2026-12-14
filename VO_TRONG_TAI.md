# Võ Trọng Tài

## Nhiệm vụ theo báo cáo

Trưởng nhóm: điều phối, tổng hợp và rà soát báo cáo; định hướng giao diện chung.

## Phạm vi code đề xuất phụ trách

- Cấu hình và điểm khởi chạy dự án: `build.gradle`, `settings.gradle`, `gradle.properties`, `gradle/libs.versions.toml`, `.gitignore`, `docker-compose.yml`.
- Hướng dẫn chạy và trải nghiệm tổng thể: `README.md`, `desktop/RunDesktop.bat`.
- Khởi chạy client và cấu hình client: `desktop/src/main/java/com/phongkham/desktop/DesktopMain.java`, `desktop/src/main/java/com/phongkham/desktop/config/ClientConfig.java`.
- Giao diện dùng chung: `desktop/src/main/java/com/phongkham/desktop/ui/UiTheme.java`, `WrapLayout.java`, `Refreshable.java`, `AuthFrame.java`, `ChangePasswordDialog.java`, `MainDashboardFrame.java`.
- Điều hướng và màn hình chủ phòng khám: `desktop/src/main/java/com/phongkham/desktop/ui/panels/owner/OwnerDashboardPanel.java`, `OwnerDoctorIncomePanel.java`, `OwnerFinancialReportPanel.java`, `OwnerPatientFinancePanel.java`; `desktop/src/main/java/com/phongkham/desktop/ui/panels/NotificationsPanel.java`.
- Tiện ích dùng chung: `desktop/src/main/java/com/phongkham/desktop/utils/DateTimeUtils.java`, `SessionManager.java`.
- Kiểm tra tích hợp giao diện với các vai trò và chuẩn bị demo toàn hệ thống.

## Dấu vết Git

Lịch sử hiện có ghi nhận commit `e0fee8a` (cấu hình chung và giao diện chung) và `b31c9dd` (gộp nhánh). Danh sách file ở trên là phạm vi phụ trách theo module hiện tại; nó không thay thế lịch sử tác giả của từng dòng code.
