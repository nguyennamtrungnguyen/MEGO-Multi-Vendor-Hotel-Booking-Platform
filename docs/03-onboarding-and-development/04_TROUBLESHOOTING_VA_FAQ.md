# XỬ LÝ SỰ CỐ THƯỜNG GẶP (TROUBLESHOOTING & FAQ)

> **Tài liệu thuộc:** Thư mục `docs/03-onboarding-and-development`  
> **Tổng hợp các sự cố thường gặp nhất trong quá trình phát triển & vận hành MEGO**

---

## 1. Sự cố 1: Mở HeidiSQL ra nhưng Database trống rỗng không có dữ liệu

### Hiện tượng:
Bạn mở HeidiSQL, kết nối vào `localhost:3306` nhưng chỉ thấy database mặc định hoặc không thấy các bảng `auth_users`, `hotel_hotels`... của MEGO.

### Nguyên nhân:
1. Máy tính của bạn đang có sẵn một tiến trình MySQL/MariaDB cài trực tiếp trên Windows (thường do cài XAMPP, Laragon hoặc MySQL Server) đang chiếm cổng `3306`.
2. Do đó, HeidiSQL đang kết nối vào MySQL của máy tính thật, chứ không phải MariaDB trong container Docker.

### Cách xử lý:
Container Docker của MEGO đã được chuyển tiếp ra cổng **`3307`**. Hãy mở lại HeidiSQL:
* Đổi **Port** từ `3306` thành **`3307`**.
* Mật khẩu root: `mego_root_pass_2026`.
* Bấm **Open** $\rightarrow$ Bạn sẽ thấy ngay toàn bộ 40+ bảng và dữ liệu mẫu đầy đủ.

---

## 2. Sự cố 2: Lỗi Log "Socket fail to connect to mariadb. Connection refused" khi khởi động

### Hiện tượng trong log:
```text
Socket fail to connect to mariadb. Connection refused (connect failed)
Unable to determine Dialect without JDBC metadata
```

### Nguyên nhân:
Khi vừa gõ lệnh `docker compose up`, container MariaDB cần khoảng 10-15 giây để khởi tạo engine InnoDB và tạo cấu trúc database lần đầu. `core-business-service` khởi động nhanh hơn nên cố kết nối khi MariaDB chưa sẵn sàng mở cổng.

### Cách xử lý:
Nhờ cấu hình `restart: unless-stopped`, Docker sẽ tự động thử lại sau vài giây khi MariaDB hoàn tất khởi động. Bạn chỉ cần đợi khoảng 15-20 giây là service sẽ tự kết nối thành công và chuyển sang trạng thái **Healthy**.

---

## 3. Sự cố 3: Lỗi Biên dịch "illegal character: '\ufeff'" khi chạy Maven

### Hiện tượng:
```text
[ERROR] illegal character: '\ufeff'
[ERROR] class, interface, enum, or record expected
```

### Nguyên nhân:
Một số trình soạn thảo trên Windows (như Notepad hoặc lệnh PowerShell `Set-Content`) tự động lưu file mã nguồn với ký tự Byte Order Mark (UTF-8 with BOM). Trình biên dịch Java (`javac`) không chấp nhận ký tự này ở đầu file `.java`.

### Cách xử lý:
Chạy lệnh PowerShell sau để tự động loại bỏ UTF-8 BOM khỏi toàn bộ file mã nguồn:
```powershell
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)
Get-ChildItem -Path "core-business-service", "ai-service", "tracking-service" -Filter "*.java" -Recurse | ForEach-Object {
    $text = [System.IO.File]::ReadAllText($_.FullName)
    [System.IO.File]::WriteAllText($_.FullName, $text, $utf8NoBom)
}
```

---

## 4. Sự cố 4: Lỗi "There is insufficient memory for the Java Runtime Environment" khi build

### Hiện tượng:
```text
[error][cds] Failed to commit static region #0 (ReadWrite)
There is insufficient memory for the Java Runtime Environment to continue.
```

### Nguyên nhân:
Tính năng Class Data Sharing (CDS) của Java 21 trên Windows bị phân mảnh bộ nhớ ảo (`mmap` không tìm được vùng nhớ liền kề).

### Cách xử lý:
Tắt tính năng chia sẻ bộ nhớ và giới hạn Heap size của Maven trước khi build:
```powershell
$env:MAVEN_OPTS = "-Xmx1024m -Xms256m -Xshare:off"
mvn clean package -DskipTests
```

---

## 5. Sự cố 5: Xung đột Cổng khi Khởi chạy Docker (Port is already allocated)

### Hiện tượng:
```text
Error response from daemon: driver failed programming external connectivity on endpoint ... Bind for 0.0.0.0:8080 failed: port is already allocated
```

### Cách xử lý:
Kiểm tra xem tiến trình nào đang chiếm cổng trên Windows bằng lệnh:
```powershell
# Kiểm tra tiến trình đang dùng cổng (ví dụ cổng 8080)
netstat -ano | findstr :8080

# Xem tên tiến trình đó theo PID (ví dụ PID là 12345)
Get-Process -Id 12345

# Tắt tiến trình xung đột (nếu không cần thiết)
Stop-Process -Id 12345 -Force
```
Hoặc chỉnh sửa cổng host trong file `.env` hoặc file [infrastructure/docker-compose.yml](file:///d:/Workspace/2026/MEGO–Multi-Vendor-Hotel-Booking-Platform/infrastructure/docker-compose.yml) (ví dụ đổi `8080:8080` thành `8088:8080`).

---

## 6. Sự cố 6: Muốn Xóa Dữ liệu Cũ để Hệ thống Tự động Nạp Lại Dữ liệu Mẫu (Reset DB)

Nếu bạn lỡ xóa hoặc làm sai lệch dữ liệu trong lúc kiểm thử và muốn đưa toàn bộ cơ sở dữ liệu về trạng thái ban đầu:

```powershell
# 1. Dừng và xóa toàn bộ dữ liệu volumes
docker compose -f infrastructure/docker-compose.yml down -v

# 2. Khởi động lại toàn bộ
docker compose -f infrastructure/docker-compose.yml up -d --build
```
Hệ thống sẽ tạo mới hoàn toàn các volume và `CoreDataSeeder` sẽ tự động nạp lại 8 khách sạn, tiện ích, phòng và tài khoản test từ đầu.

