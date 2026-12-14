# Hệ thống quản lý Phòng khám Lê Lợi (Desktop + TCP Server + Docker PostgreSQL)

Dự án sử dụng **Java Desktop (Java Swing)** cho cả ứng dụng khách (`:desktop`) và máy chủ quản trị (`:server`), giao tiếp thuần **TCP Socket** (kết nối bền vững, `SYS_PING` định kỳ 15 giây, JSON UTF-8 theo dòng & truyền File nhị phân) với **PostgreSQL chạy trong Docker** (`clinic-postgres`).

## Kiến trúc & Giao diện Server (4 Tab)
1. **Server & Kết nối**: Bật/tắt cổng TCP (mặc định `8888`), xem danh sách Client đang kết nối (`IP:cổng`, tài khoản, vai trò, số gói nhận), ngắt kết nối client, khóa/mở khóa IP (Lock IP), thống kê yêu cầu theo `action`, và theo dõi gói tin `NHẬN` / `GỬI` theo thời gian thực (đã che mật khẩu/token).
2. **Log hoạt động**: Lọc theo mức (`INFO` / `WARN` / `ERROR`), tìm kiếm theo action/tài khoản/IP/nội dung, đo độ trễ `ms`, xuất `.log`, `.txt`, `.json`.
3. **Quản lý lỗi**: Lọc theo trạng thái (`Chưa xem` / `Đã xử lý`) và mã lỗi, thống kê theo mã lỗi & action, đánh dấu đã xử lý, xem chi tiết payload đã che, xuất `.log`, `.txt`, `.json`.
4. **CSDL Docker & File TCP**: Thống kê trực tiếp số dòng các bảng trong PostgreSQL Docker và xem file truyền qua TCP.

---

## Cách chạy với Docker + Server + Desktop Client

### 1. Khởi động PostgreSQL bằng Docker

Lần đầu tiên (chỉ chạy 1 lần để tạo container `clinic-postgres` và volume `clinic-pgdata`):
```powershell
docker compose up -d
```
*(Hoặc tạo bằng `docker run`: `docker run -d --name clinic-postgres -e POSTGRES_DB=clinic_db -e POSTGRES_USER=postgres -e POSTGRES_PASSWORD=postgres -p 5433:5432 -v clinic-pgdata:/var/lib/postgresql/data postgres:16`)*

Từ các lần sau khi bật máy, chỉ cần khởi động container:
```powershell
docker start clinic-postgres
docker ps --filter name=clinic-postgres
```
Đợi khoảng 5 giây sau khi `STATUS` hiện `Up` rồi chạy Server.

Kiểm tra các bảng dữ liệu trong PostgreSQL:
```powershell
docker exec -it clinic-postgres psql -U postgres -d clinic_db -c "\dt"
```

### 2. Chạy Server TCP (mở trước và giữ luôn chạy)

```powershell
cd "d:\laptrinhmang - Copy"
java -jar server\target\clinic-server.jar
```
Hoặc chạy bằng script: `.\server\RunServer.bat`

### 3. Chạy Desktop Client

```powershell
java -jar desktop\target\clinic-desktop.jar
```
Hoặc chạy bằng script: `.\desktop\RunDesktop.bat`, hoặc nhấn `F5` trong VS Code chọn **`Run Server + Desktop Client`**.

### Tài khoản mẫu (Mật khẩu: `123456`)

| Vai trò | Tài khoản |
|---|---|
| Bệnh nhân | `benhnhan@gmail.com` |
| Lễ tân giao ca | `letan@gmail.com` |
| Lễ tân nhận ca | `letan2@gmail.com` |
| Phụ tá | `dieuduong@phongkham.test` |
| Bác sĩ | `bacsi@gmail.com` |
| Bác sĩ thay thế cùng chuyên khoa | `bacsi2@phongkham.test` |
| Kế toán | `ketoan@phongkham.test` |
| Quản lý nhân sự | `nhansu@phongkham.test` |
| Quản lý vận hành | `vanhanh@phongkham.test` |
| Kỹ thuật cơ sở vật chất | `kythuat@phongkham.test` |
| Admin | `admin@gmail.com` |
| Chủ phòng khám | `chuphongkham@gmail.com` |

### Thử nghiệm nghiệp vụ kế toán

Đăng nhập bằng `ketoan@phongkham.test` / `123456`. Mở **Hóa đơn & Thanh toán**, chọn lịch hẹn đã tiếp nhận để xem hóa đơn, lập hóa đơn nháp và ghi nhận thanh toán (tiền mặt hoặc chuyển khoản). Tab **Lương & Đối soát** dùng để lập bảng lương, ghi chi phí theo đề xuất đã duyệt và gửi yêu cầu điều chỉnh thanh toán; chủ phòng khám/quản lý vận hành xử lý các bước duyệt theo quyền.

## Kiểm thử & Đóng gói lại JAR

```powershell
$env:JAVA_HOME = "D:\DAU_2027\Lap trinh di dong\jbr"
.\gradlew.bat :server:test :desktop:test :server:serverJar :desktop:desktopJar
```
