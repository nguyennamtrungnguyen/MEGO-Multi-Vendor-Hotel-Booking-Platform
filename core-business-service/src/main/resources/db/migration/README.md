# Migration schema của core-business-service (Flyway)

Staging và production chạy với `SPRING_PROFILES_ACTIVE=prod`: Flyway áp các file ở thư mục này, còn Hibernate chỉ **kiểm tra** entity khớp schema (`ddl-auto=validate`), không tự sửa. Máy dev vẫn dùng `ddl-auto=update` như trước, nên bạn không bị chậm khi thử nghiệm.

## Khi đổi entity (thêm, đổi, xóa cột hoặc bảng)

1. Sửa entity như thường lệ.
2. Thêm **một file migration mới** ở thư mục này, tên `V<số-tiếp-theo>__<mô-tả-ngắn>.sql`, ví dụ `V2__add_booking_source.sql`. Số phải lớn hơn mọi file hiện có.
3. **Không sửa file đã có** (nhất là `V1__baseline_schema.sql`) sau khi đã merge: Flyway lưu checksum, sửa sẽ làm bản chạy thật không khởi động được.
4. CI sẽ chạy migration trên MariaDB thật rồi để Hibernate kiểm tra. Quên migration thì CI đỏ với thông báo thiếu cột hay bảng.

Mẹo để migration an toàn khi chạy lại hoặc khi máy dev đã có sẵn cột do `ddl-auto=update` thêm:

```sql
ALTER TABLE booking_bookings ADD COLUMN IF NOT EXISTS source VARCHAR(30) NULL;
CREATE TABLE IF NOT EXISTS ...;
CREATE INDEX IF NOT EXISTS idx_x ON t (c);
```

## Nguyên tắc để quay lui mã không hỏng dữ liệu

Quay lui chỉ đổi lại mã, không đổi lại schema. Vì vậy phát hành theo hai bước khi cần xóa hoặc đổi tên:

- Bản A: thêm cột mới, mã ghi vào cả hai.
- Bản B (sau khi A ổn định): bỏ mã dùng cột cũ.
- Bản C: xóa cột cũ.

## CSDL đã tồn tại

CSDL do `ddl-auto=update` tạo trước đây không có bảng `flyway_schema_history`. Lần đầu chạy với profile `prod`, Flyway nhận nó là phiên bản 1 (`baseline-on-migrate`) và bỏ qua V1; từ đó các file V2 trở đi được áp bình thường. Nên sao lưu trước (`scripts/backup.sh`).
