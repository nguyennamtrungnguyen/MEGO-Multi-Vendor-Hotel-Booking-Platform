# CI và quy trình merge

Tài liệu ngắn cho người đóng góp và người quản trị repo. Phần deploy lên máy chủ xem [DEPLOY.md](DEPLOY.md).

## CI làm gì

Workflow [`workflows/ci.yml`](workflows/ci.yml) chạy trên mọi Pull Request vào `main` và mỗi lần `main` có commit mới.

| Job | Nội dung | Chạy khi |
|---|---|---|
| Backend (4 dịch vụ) | `mvn verify`: build và toàn bộ test (core có kiểm tra ranh giới module) | PR đổi thư mục dịch vụ đó; push vào `main` chạy đủ |
| Frontend | `tsc -b`, ESLint (chỉ cảnh báo), `npm run build` | PR đổi `frontend/` |
| Docker build | Build thử image của dịch vụ đã đổi, không đẩy đi đâu | Sau khi test đạt |
| Migration khớp entity | Chạy toàn bộ migration Flyway trên MariaDB thật rồi để Hibernate kiểm tra; quên viết migration khi đổi entity thì đỏ | PR đổi `core-business-service` |
| docker-compose | `docker compose config` với `.env.example` và `.env.prod.example`, kiểm tra script deploy | Luôn chạy |
| **ci-ok** | Gom kết quả các job trên | Luôn chạy |

ESLint hiện còn 88 lỗi có sẵn từ trước nên chưa chặn merge. Khi dọn xong, bỏ `continue-on-error: true` ở bước ESLint.

## Bật bảo vệ nhánh `main` (làm một lần, cần quyền admin repo)

GitHub → **Settings → Branches → Add branch protection rule**, nhánh `main`:

1. **Require a pull request before merging**, yêu cầu ít nhất 1 người duyệt.
2. **Require status checks to pass before merging**, chọn đúng một check là **`ci-ok`**. Các job bị bỏ qua do không đổi file sẽ không chặn merge.
3. **Require branches to be up to date before merging**.
4. Tắt cho phép push thẳng và force-push vào `main`.

## Biến môi trường và bí mật

- Chạy local: `cp .env.example .env`. File `.env` **không được commit** (đã nằm trong `.gitignore`). Thiếu `.env` thì compose và các dịch vụ vẫn chạy bằng giá trị mặc định cho máy dev.
- Production: đặt `SPRING_PROFILES_ACTIVE=prod`. Khi đó thiếu `JWT_SECRET`, `INTERNAL_API_TOKEN`, `APP_CORS_ALLOWED_ORIGINS` hoặc `APP_FRONTEND_URL` thì dịch vụ **từ chối khởi động** thay vì dùng khóa mặc định công khai trong mã nguồn.

### Việc cần làm vì `.env` từng nằm trong git

File `.env` đã được commit (commit `8c2d220` trở đi), nên các giá trị trong đó vẫn đọc được trong lịch sử git dù bây giờ đã bỏ khỏi repo. Cần:

1. Bỏ `.env` khỏi theo dõi của git nhưng giữ nguyên file trên máy bạn:
   ```
   git rm --cached .env
   ```
2. **Tạo giá trị mới cho mọi bí mật từng nằm trong file đó** và coi giá trị cũ là đã lộ: `JWT_SECRET`, `INTERNAL_API_TOKEN`, `GEMINI_API_KEY`, mật khẩu SMTP (`MAIL_PASSWORD`), mật khẩu các DB và RabbitMQ.
   - Tạo chuỗi ngẫu nhiên: `openssl rand -base64 48`
   - Đổi `JWT_SECRET` sẽ làm mọi phiên đăng nhập đang có hết hiệu lực.
3. Không cần xóa lịch sử git nếu đã đổi toàn bộ bí mật. Xóa lịch sử (ví dụ `git filter-repo`) làm đổi mã commit của mọi nhánh và buộc cả nhóm clone lại, nên chỉ làm khi thật sự cần.

## Chạy lại các bước CI trên máy

```
# Backend (thay core-business-service bằng api-gateway, ai-service, tracking-service)
cd core-business-service && ./mvnw -B verify

# Frontend
cd frontend && npm ci && npx tsc -b && npm run lint && npm run build

# Cấu hình compose
docker compose --env-file .env.example -f infrastructure/docker-compose.yml config --quiet
```

## Quy tắc khi merge

- Mỗi PR phải đạt `ci-ok` trước khi merge. Đừng tắt hay sửa test để qua CI mà không nêu lý do trong PR.
- Không commit `.env`, khóa API, mật khẩu hay token, kể cả khóa "chỉ để thử".
- Đổi entity (bảng dữ liệu) phải kèm file migration mới trong `core-business-service/src/main/resources/db/migration/` (xem `README.md` ở đó). Không sửa file migration đã merge. CI sẽ đỏ nếu quên.
