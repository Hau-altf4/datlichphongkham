# Nguyễn Cao Hậu

## Nhiệm vụ theo báo cáo

Phân tích nghiệp vụ: làm rõ yêu cầu, tác nhân, phân quyền và phạm vi hệ thống.

## Phạm vi code đề xuất phụ trách

- Đối chiếu quy tắc phân quyền vai trò với yêu cầu nghiệp vụ và cập nhật ma trận quyền tại `server/src/com/phongkham/server/ClinicPermissions.java`.
- Rà soát màn hình tài khoản, vai trò và kiểm soát truy cập trong `desktop/src/main/java/com/phongkham/desktop/ui/panels/admin/AdminUsersPanel.java`.
- Rà soát lịch sử thao tác và cấu hình vận hành trong `desktop/src/main/java/com/phongkham/desktop/ui/panels/admin/AdminAuditLogsPanel.java` và `AdminConfigPanel.java`.
- Phạm vi màn hình quản trị hệ thống để đối chiếu quyền/tác nhân: `AdminDashboardPanel.java`, `AdminDoctorsPanel.java`, `AdminRoomsPanel.java` trong cùng thư mục `desktop/src/main/java/com/phongkham/desktop/ui/panels/admin/`.
- Bổ sung/đối chiếu đặc tả yêu cầu, tác nhân, phạm vi quyền và tiêu chí nghiệm thu trong tài liệu nhóm; kiểm tra mỗi quyền được kiểm tra ở server, không chỉ ẩn nút ở client.
- Phối hợp với người phụ trách giao thức và dữ liệu khi rà soát xác thực/phân quyền ở `server/src/com/phongkham/server/ClinicProtocol.java` và `ServerDatabase.java`.

## Lưu ý về lịch sử Git

Trong lịch sử Git hiện có, mình chưa tìm thấy commit mang tên Nguyễn Cao Hậu. Nhiệm vụ phân tích nghiệp vụ có trong báo cáo nhóm; phạm vi code phía trên là phần được đề xuất để gắn với nhiệm vụ đó và cần được Nguyễn Cao Hậu thực hiện/đối chiếu trước khi giới thiệu là đóng góp code. Không nên ghi đây là tác giả của các commit cũ.
