# Deploy lên máy chủ (staging và production)

Mô hình: **1 máy chủ Linux chạy Docker Compose**. Mỗi môi trường là một thư mục riêng và một project compose riêng, nên staging và production chạy được cùng một máy (khác cổng) hoặc hai máy khác nhau.

```
merge vào main → CI đạt → dựng 5 image, đẩy lên GHCR gắn mã commit → tự cập nhật STAGING
                                                                      (sao lưu → cập nhật → chờ khỏe → lỗi thì quay lui)
git tag vX.Y.Z → kiểm tra (commit trên main, CI đạt, image có sẵn) → gắn tag vX.Y.Z cho CHÍNH các image đó
              → người duyệt bấm đồng ý → sao lưu DB → cập nhật PRODUCTION → chờ khỏe → lỗi thì quay lui
```

Production chạy đúng các image đã chạy ở staging, không dựng lại, nên cái đã thử là cái được phát hành.

## Cách nhanh: có link internet bằng một lệnh (bản test nhiều người)

Dành cho giai đoạn thử nghiệm (ví dụ 10 máy truy cập cùng lúc): không cần GitHub Actions, registry hay mua tên miền.

1. Thuê một máy chủ **Ubuntu hoặc Debian** (tối thiểu 4 GB RAM, 15 GB ổ đĩa trống; khuyến nghị 4 vCPU và 8 GB RAM).
2. SSH vào máy, clone mã nguồn rồi chạy:
   ```
   git clone <địa-chỉ-repo> mego && cd mego
   sudo bash scripts/quickstart.sh
   ```
3. Sau vài phút script in ra **đường link HTTPS** (dạng `https://203-0-113-5.sslip.io`, hoặc tên miền riêng nếu đặt `MEGO_DOMAIN`) cùng danh sách tài khoản mẫu. Gửi link cho 10 người thử.

Script cài Docker, tạo swap nếu thiếu RAM, tạo `.env` với bí mật ngẫu nhiên, dựng 5 image ngay trên máy, chạy 10 container, đặt Caddy (HTTPS tự động), mở tường lửa cổng 22/80/443, đặt cron sao lưu và giám sát. Chạy lại được nhiều lần; không tạo lại bí mật nếu `.env` đã có.

```
sudo bash scripts/quickstart.sh update     # lấy mã mới, dựng lại, cập nhật (sao lưu trước, lỗi tự quay lui)
sudo bash scripts/quickstart.sh status     # tình trạng, bản đang chạy, sao lưu gần nhất
```

Tùy chọn qua biến môi trường (đầu file `scripts/quickstart.sh` liệt kê đủ): `MEGO_DOMAIN`, `GEMINI_API_KEY`, `MAIL_HOST`/`MAIL_PORT`/`MAIL_USERNAME`/`MAIL_PASSWORD` (SMTP thật), `ALERT_WEBHOOK_URL`.

**Hai điều cần biết cho bản test:**

- **Tài khoản mẫu mặc định bật** (`SEED_DEMO_DATA=true`): khách `customer@mego.vn`, `khachhang@gmail.com`; đối tác `partner@mego.vn`, `partner@sunrise-danang.vn`, `partner.pending@mego.vn`, `partner.rejected@mego.vn`; quản trị `admin@mego.vn`, kèm khách sạn demo. Mật khẩu của chúng là **công khai trong mã nguồn**, nên ai biết link đều đăng nhập được, kể cả quản trị. Chỉ phù hợp bản test. Trước khi nhập dữ liệu thật: đặt `SEED_DEMO_DATA=false` trong `.env` (và `BOOTSTRAP_ADMIN_EMAIL`/`BOOTSTRAP_ADMIN_PASSWORD` để tạo quản trị riêng, mật khẩu từ 12 ký tự), rồi chạy `update`. Dữ liệu mẫu đã tạo vẫn nằm trong CSDL; muốn sạch hoàn toàn thì khôi phục từ bản sao lưu trước khi bật dữ liệu mẫu hoặc tạo lại môi trường.
- **Email OTP đăng ký cần SMTP thật.** Chưa cấu hình thì người mới không đăng ký được (email không gửi đi); họ dùng tài khoản mẫu. SMTP miễn phí đủ cho 10 người: Gmail (mật khẩu ứng dụng), Brevo, Resend... Đặt `MAIL_*` trong `.env` rồi chạy `update`.

### Kiểm tra tải trước khi mời người thử

```
node scripts/loadtest.mjs --url https://<link-của-bạn> --users 10 --duration 60 --login customer@mego.vn:Customer@123
```

Mô phỏng 10 người cùng xem trang chủ, điểm đến, danh sách khách sạn và đăng nhập, rồi in số yêu cầu mỗi giây, tỷ lệ lỗi, p50/p95/p99. Thêm `--book <mã-khách-sạn>:<mã-hạng-phòng>` (số, xem trong CSDL) để cả nhóm **cùng lúc đặt một hạng phòng, cùng ngày**: bài thử này đã tìm ra ba lỗi va chạm thật (xem phần dưới) nên nên chạy trước khi mời người dùng. Mã thoát 0 khi p95 không quá 1500 ms và lỗi không quá 1%. Tăng `--users` để tìm giới hạn của máy chủ bạn thuê. (Chạy thử trên máy dev 16 nhân với cấu hình này: 60 người ảo, khoảng 136 yêu cầu/giây, p95 29 ms. Máy chủ thuê yếu hơn nhiều, nên hãy đo trên chính link thật.)

### Ba lỗi va chạm đã tìm thấy và sửa khi thử nhiều người cùng lúc

Chạy thử nhiều người song song trên bản dựng sẵn thì lộ ba lỗi mà một người dùng đơn lẻ không bao giờ gặp (cả ba đều trả HTTP 500):

1. **Nhiều người đăng nhập cùng một tài khoản** (cả nhóm dùng chung tài khoản mẫu): MariaDB 11.6+ từ chối lệnh ghi giờ đăng nhập (lỗi 1020 "Record has changed since last read"). Sửa: ghi giờ đăng nhập bằng một câu `UPDATE` và không để lỗi ghi phụ làm hỏng đăng nhập; đồng thời đặt `--innodb-snapshot-isolation=0` cho MariaDB trong cả hai file compose.
2. **Nhiều người đặt cùng một hạng phòng, cùng ngày chưa có dòng tồn kho**: cùng chèn dòng tồn kho nên trùng khóa `uq_inv_room_type_date`. Sửa: chèn kiểu "bỏ qua nếu đã có".
3. **Cùng lúc tạo và khóa các đêm tồn kho**: các giao dịch khóa chéo nhau (deadlock). Sửa: mọi đơn cùng hạng phòng đi qua một khóa trên dòng hạng phòng, người sau chờ người trước.

Sau khi sửa, 10 đến 12 yêu cầu song song (đăng nhập, đặt phòng, nhiều tài khoản và hạng phòng) đều không còn lỗi hệ thống. Test hồi quy: `ConcurrentHoldIntegrationTest`.

### Máy chủ miễn phí: Oracle Cloud Always Free, từng bước

Oracle cho miễn phí lâu dài một máy ARM tới 4 nhân, 24 GB RAM và 200 GB ổ: đủ chạy toàn bộ hệ thống. Mọi image gốc của dự án đều có bản ARM64.

1. **Đăng ký** tại cloud.oracle.com (Sign up). Cần thẻ để xác minh; tài khoản Free Tier không bị trừ tiền nếu chỉ dùng tài nguyên "Always Free". **Home Region** chọn một lần, không đổi được: Singapore gần Việt Nam nhất. Máy ARM miễn phí chỉ tạo được ở Home Region.
2. **Tạo khóa SSH** trên máy bạn (nếu chưa có), PowerShell: `ssh-keygen -t ed25519`, rồi xem khóa công khai: `type $env:USERPROFILE\.ssh\id_ed25519.pub`.
3. **Tạo máy**: Compute → Instances → Create instance.
   - Image: **Canonical Ubuntu 24.04** (hoặc 22.04).
   - Shape: Change shape → **Ampere** → `VM.Standard.A1.Flex`, **4 OCPU, 24 GB** (mức tối đa miễn phí).
   - Networking: để mặc định tạo VCN và subnet công khai, chọn **Assign a public IPv4 address**.
   - Add SSH keys: **Paste public keys**, dán nội dung file `.pub` ở bước 2.
   - Boot volume: đặt 100 GB (miễn phí tới 200 GB tổng).
   - Báo **"Out of capacity"**: Oracle hết máy ARM ở vùng đó lúc này. Thử lại sau vài giờ, hoặc thử Availability Domain khác. Nâng tài khoản lên Pay As You Go (vẫn miễn phí cho tài nguyên Always Free) thường dễ có máy hơn, nhưng khi đó tạo thứ vượt mức miễn phí sẽ bị tính tiền.
4. **Mở cổng 80 và 443** ở tường lửa của Oracle: trang instance → Subnet → Security Lists → Default Security List → Add Ingress Rules: Source CIDR `0.0.0.0/0`, IP Protocol TCP, Destination Port `80`; thêm một luật nữa cho `443`. (Tường lửa bên trong máy do `quickstart.sh` tự mở.)
5. **Thử SSH** từ máy bạn: `ssh ubuntu@<IP-công-khai>`.
6. **Đưa mã lên và chạy** (từ thư mục dự án trên máy bạn, Git Bash). Script gửi cả thay đổi chưa commit, không gửi `.env` của bạn:
   ```
   bash scripts/push-to-server.sh ubuntu@<IP-công-khai> install
   ```
   Lần đầu mất 10 đến 20 phút. Cuối cùng in ra link `https://<IP>.sslip.io` và danh sách tài khoản mẫu.
7. **Cập nhật về sau**: `bash scripts/push-to-server.sh ubuntu@<IP-công-khai> update`.
8. **Giữ giao diện trên Vercel** (tùy chọn): `bash scripts/deploy-vercel.sh https://<IP>.sslip.io mego-test`, rồi thêm địa chỉ Vercel vào `APP_CORS_ALLOWED_ORIGINS` trong `/opt/mego/production/.env` trên máy chủ và chạy lại bước 7. Hoặc dùng thẳng link `sslip.io` của máy chủ.

Lưu ý: Oracle có thể thu hồi máy Always Free bị coi là "nhàn rỗi" lâu ngày (CPU, mạng, bộ nhớ dùng rất thấp trong 7 ngày). Hệ thống chạy 10 container nên ít khi rơi vào trường hợp này, nhưng hãy giữ sao lưu ra ngoài (`OFFSITE_*`).

### Tự đồng bộ từ GitHub lên máy Oracle và Vercel

Sau khi bật, mỗi lần merge vào `main`: CI chạy test → workflow **Deploy staging** dựng image (gồm bản ARM64 cho máy Oracle) và đẩy lên GHCR → SSH vào máy Oracle, sao lưu, cập nhật, chờ khỏe (lỗi thì tự quay lui) → dựng lại giao diện trên Vercel trỏ về máy Oracle. Không cần làm gì trên máy bạn.

1. **Đưa mọi thay đổi lên GitHub trước** (commit, push, merge vào `main` của repo sẽ chạy Actions). Máy chủ chỉ nhận đúng những gì có trên `main`.
2. **Cài máy Oracle dưới tên môi trường `staging`** (workflow cập nhật stack `mego-staging` ở `/opt/mego/staging`), kèm địa chỉ Vercel vào CORS:
   ```
   bash scripts/push-to-server.sh ubuntu@<IP> install MEGO_ENV=staging EXTRA_CORS_ORIGINS=https://mego-test.vercel.app
   ```
3. **Khóa SSH riêng cho GitHub Actions** (không dùng khóa cá nhân), trên máy bạn:
   ```
   ssh-keygen -t ed25519 -f mego_ci -N ""
   ssh ubuntu@<IP> "cat >> ~/.ssh/authorized_keys" < mego_ci.pub
   ssh-keyscan <IP>
   ```
4. **GitHub → Settings → Environments → `staging`:**
   - Secrets: `STAGING_SSH_HOST` = IP, `STAGING_SSH_USER` = `ubuntu`, `STAGING_SSH_KEY` = nội dung file `mego_ci` (khóa riêng), `STAGING_SSH_KNOWN_HOSTS` = kết quả `ssh-keyscan`, `VERCEL_TOKEN` = token tạo ở vercel.com/account/tokens.
   - Variable: `STAGING_URL` = `https://<IP-có-gạch-ngang>.sslip.io` (link quickstart in ra, không có `/` cuối).
5. **GitHub → Settings → Secrets and variables → Actions → Variables (cấp repo):**
   - `STAGING_ENABLED` = `true`
   - `IMAGE_PLATFORMS` = `linux/arm64` (máy chủ duy nhất là ARM: dựng nhanh gấp đôi; bỏ trống thì dựng cả amd64 và arm64)
   - `VERCEL_ENABLED` = `true`, `VERCEL_URL` = `https://mego-test.vercel.app`
   - `VERCEL_ORG_ID`, `VERCEL_PROJECT_ID`: lấy trong `frontend/.vercel/project.json` trên máy bạn (có sau lần chạy `deploy-vercel.sh` đầu tiên).
6. Xóa file khóa `mego_ci` trên máy bạn sau khi đã dán vào GitHub.

Dựng ARM64 trên máy chủ của GitHub dùng giả lập nên lần đầu có thể mất 20 đến 40 phút; các lần sau nhanh hơn nhờ cache. Phát hành production theo tag (`deploy-production.yml`) vẫn dùng đúng các image này.

### Cách tạm không cần máy chủ: giao diện trên Vercel, backend trên máy bạn qua tunnel

Dùng khi chỉ cần một đường link để vài người thử, không thuê máy chủ. Giao diện nằm trên Vercel (miễn phí); Vercel chuyển `/api` và `/uploads` về backend đang chạy trên máy bạn qua một tunnel.

```
vercel login                                   # một lần, tài khoản Vercel của bạn
bash scripts/start-tunnel.sh 8080              # giữ cửa sổ mở; in ra link tunnel
bash scripts/deploy-vercel.sh <link-tunnel> mego-test --update-cors
```

Script thứ hai in địa chỉ `https://mego-test.vercel.app` để gửi cho người thử. `--update-cors` thêm địa chỉ Vercel vào `APP_CORS_ALLOWED_ORIGINS` rồi khởi động lại gateway và core (bắt buộc, nếu không các thao tác ghi bị chặn).

Giới hạn cần biết:
- Link chỉ sống khi máy bạn bật, stack đang chạy và tunnel còn mở. Link tunnel **đổi** mỗi lần chạy (và `localhost.run` tự đổi tên miền theo thời gian): khi đổi, chạy lại lệnh thứ hai với link mới.
- Chọn tunnel quan trọng. Đo thực tế bài thử 10 người qua link Vercel: `localhost.run` (qua `ssh`) chỉ được khoảng 1 yêu cầu mỗi giây, p95 khoảng 20 giây, có yêu cầu quá thời gian; **Cloudflare Tunnel** (`cloudflared`) được khoảng 8 yêu cầu mỗi giây, p95 khoảng 650 ms, 0% lỗi. Hãy dùng `cloudflared` (bản Windows: tải từ github.com/cloudflare/cloudflared/releases, kiểm tra SHA-256, thêm vào PATH); `start-tunnel.sh` tự chọn nó khi có.
- Mọi người có link đều vào được hệ thống (kể cả bằng tài khoản mẫu quản trị). Chỉ dùng cho bản test.
- Để link ổn định và nhanh, dùng máy chủ thật với `scripts/quickstart.sh`.

### Nâng quy mô sau bản test

| Mức | Việc cần làm |
|---|---|
| 10 đến vài chục người | Một máy chủ 4 vCPU, 8 GB như trên. Theo dõi `docker stats` khi có tải. |
| Vài chục đến vài trăm | Thuê máy lớn hơn (8 vCPU, 16 GB), tăng `mem_limit` trong `docker-compose.prod.yml`. Đo lại bằng `loadtest.mjs`. |
| Hơn nữa | Tách CSDL (MariaDB, PostgreSQL, MongoDB) ra máy riêng hoặc dịch vụ quản lý; đặt frontend sau CDN. |
| Chạy nhiều bản `core-business-service` | **Chưa sẵn sàng.** Core có các tác vụ chạy nền theo lịch (hết hạn giữ phòng, tự chuyển tiền cho khách sạn, đẩy sự kiện outbox) sẽ chạy nhân đôi nếu có hai bản, và thư mục `uploads` đang nằm trên ổ của một máy. Cần thêm khóa tác vụ (ví dụ ShedLock) và lưu file lên kho dùng chung (S3 hoặc tương đương) trước khi nhân bản. |

Việc chuyển từ bản test sang chạy thật theo quy trình đầy đủ (GitHub Actions, staging, production có người duyệt) mô tả ở các phần dưới; hai cách dùng chung `docker-compose.prod.yml` và các script nên chuyển sang lúc nào cũng được.

## Thành phần

| File | Vai trò |
|---|---|
| `scripts/quickstart.sh` | Từ máy chủ trắng đến link HTTPS công khai bằng một lệnh; cũng dùng để cập nhật |
| `scripts/loadtest.mjs` | Kiểm tải nhẹ: N người dùng ảo, in p50/p95/p99 và tỷ lệ lỗi |
| `.github/workflows/deploy-staging.yml` | Dựng image, đẩy GHCR, cập nhật staging |
| `.github/workflows/deploy-production.yml` | Phát hành theo tag `vX.Y.Z`, có người duyệt; cũng dùng để quay lui |
| `infrastructure/docker-compose.prod.yml` | Compose cho máy chủ: image dựng sẵn, đóng cổng DB, giới hạn bộ nhớ, xoay vòng log |
| `scripts/deploy.sh` | Chạy trên máy chủ: sao lưu, cập nhật, chờ khỏe, quay lui |
| `scripts/backup.sh` | Sao lưu MariaDB, PostgreSQL, MongoDB và thư mục uploads |
| `scripts/restore.sh` | Khôi phục từ bản sao lưu |
| `scripts/backup-offsite.sh` | Chép bản sao lưu ra ngoài máy chủ (rclone, rsync hoặc thư mục ngoài) |
| `scripts/monitor.sh` | Giám sát trên máy chủ, cảnh báo qua webhook (chạy bằng cron) |
| `.github/workflows/health-check.yml` | Kiểm tra từ bên ngoài mỗi 15 phút, mở Issue khi lỗi |
| `core-business-service/src/main/resources/db/migration/` | Migration schema (Flyway) của core |
| `infrastructure/.env.prod.example` | Mẫu `.env` của máy chủ |
| `infrastructure/Caddyfile.example` | Mẫu cấu hình HTTPS |

## Chuẩn bị máy chủ (làm một lần)

Khi nhàn rỗi, mỗi môi trường dùng khoảng 1,6 GB RAM (đo trên bản diễn tập: 4 dịch vụ Java và 5 kho dữ liệu). Compose đặt giới hạn bộ nhớ tổng khoảng 6 GB để chịu tải. Khuyến nghị tối thiểu 4 GB cho một môi trường, và 8 GB nếu staging và production dùng chung máy. Hãy theo dõi `docker stats` khi có tải thật rồi chỉnh `mem_limit`.

1. **Docker**: cài Docker Engine và Docker Compose plugin (bản 2.24 trở lên) theo hướng dẫn chính thức.
2. **User deploy** không có quyền root, thuộc nhóm `docker`, đăng nhập bằng khóa SSH (tắt đăng nhập bằng mật khẩu).
3. **Tường lửa**: chỉ mở cổng 22, 80, 443.
4. **Thư mục môi trường** (mỗi môi trường một thư mục):
   ```
   sudo mkdir -p /opt/mego/staging /opt/mego/production && sudo chown deploy:deploy /opt/mego/staging /opt/mego/production
   ```
5. **`.env` của môi trường**: chép `infrastructure/.env.prod.example` thành `/opt/mego/<môi-trường>/.env`, điền giá trị thật, rồi `chmod 600`. Staging và production phải dùng **bí mật khác nhau**, **cổng `FRONTEND_BIND` khác nhau** nếu chung một máy (ví dụ 5173 và 5174), và `APP_CORS_ALLOWED_ORIGINS`/`APP_FRONTEND_URL` đúng tên miền của từng môi trường.
6. **Caddy** (HTTPS tự động): cài Caddy, chép `infrastructure/Caddyfile.example` thành `/etc/caddy/Caddyfile`, đổi tên miền và cổng (khớp `FRONTEND_BIND`), trỏ DNS về IP máy chủ, rồi `sudo systemctl reload caddy`.
7. **Sao lưu định kỳ** (production, nên cả staging): thêm vào crontab của user deploy (`crontab -e`). Lần deploy đầu tiên sẽ chép `backup.sh` lên máy chủ.
   ```
   17 3 * * * cd /opt/mego/production && DEPLOY_ENV=production bash backup.sh >> backup.log 2>&1
   ```
   Mặc định giữ 14 ngày, từ chối chạy nếu ổ đĩa còn dưới 1 GB. Chỉnh bằng `BACKUP_KEEP_DAYS` và `MIN_FREE_MB`.
8. **Chép sao lưu ra ngoài máy chủ**: bản sao lưu nằm cùng máy chủ nên **không cứu được khi mất cả máy**. Đặt MỘT trong ba khóa sau vào `.env` của môi trường (mẫu trong `infrastructure/.env.prod.example`); `backup.sh` sẽ tự chép sau mỗi lần sao lưu và kiểm tra lại:
   - `OFFSITE_RCLONE_REMOTE=mykho:mego/production`: dùng `rclone` (S3, Google Drive, SFTP, Backblaze...). Khuyến nghị; cần cài `rclone` và chạy `rclone config` bằng user deploy. Dữ liệu có thông tin cá nhân của khách nên nên dùng remote mã hóa (`rclone crypt`) hoặc kho đã bật mã hóa.
   - `OFFSITE_RSYNC_TARGET=backup@may-khac:/srv/mego/production`: dùng `rsync` qua SSH (có thể kèm `OFFSITE_SSH_KEY`). Phía đích tự dọn bản cũ.
   - `OFFSITE_DIR=/mnt/backup/mego`: thư mục ngoài (ổ gắn ngoài, ổ mạng đã mount). Tự dọn sau `OFFSITE_KEEP_DAYS` (mặc định 30).

   Chép ra ngoài lỗi không làm hỏng lần sao lưu (bản trên máy vẫn còn), nhưng `monitor.sh` sẽ cảnh báo nếu lâu không chép được.
9. **Giám sát trên máy chủ**: thêm vào crontab (`crontab -e`), mỗi 5 phút. Đặt `ALERT_WEBHOOK_URL` trong `.env` (Slack, Discord hoặc nơi nhận JSON có trường `text`/`content`) để nhận cảnh báo; chưa đặt thì chỉ in ra log.
   ```
   */5 * * * * cd /opt/mego/production && DEPLOY_ENV=production bash monitor.sh >> monitor.log 2>&1
   ```
   Kiểm tra: mọi container khỏe và không khởi động lại liên tục, ổ đĩa còn trống (dưới 15% thì cảnh báo), bản sao lưu mới nhất không quá 30 giờ, lần chép ra ngoài gần nhất không quá 30 giờ. Cảnh báo chỉ gửi khi trạng thái đổi, hoặc nhắc lại sau 6 giờ nếu vấn đề vẫn còn, và có tin báo khi đã phục hồi.

## Cấu hình GitHub (làm một lần)

Tạo hai Environment ở **Settings → Environments**: `staging` và `production`. Mỗi cái có các secret và biến sau (thay `STAGING` bằng `PRODUCTION` cho môi trường kia):

| Loại | Tên | Giá trị |
|---|---|---|
| Secret | `STAGING_SSH_HOST` | Địa chỉ máy chủ |
| Secret | `STAGING_SSH_USER` | User deploy |
| Secret | `STAGING_SSH_KEY` | Khóa riêng SSH của user deploy (khóa dành riêng cho CI, mỗi môi trường một khóa) |
| Secret | `STAGING_SSH_KNOWN_HOSTS` | Kết quả `ssh-keyscan -p 22 <địa-chỉ-máy-chủ>`, chạy từ máy bạn tin cậy |
| Variable | `STAGING_URL` | Địa chỉ web, ví dụ `https://staging.example.com` |
| Variable | `STAGING_DEPLOY_DIR` | Tùy chọn, mặc định `/opt/mego/staging` (production: `/opt/mego/production`) |
| Variable | `STAGING_SSH_PORT` | Tùy chọn, mặc định 22 |

**Người duyệt cho production**: ở Environment `production`, bật **Required reviewers** và chọn người được phép duyệt. Job cập nhật máy chủ sẽ dừng chờ cho tới khi họ bấm đồng ý. (Với repo riêng tư, tính năng này có thể cần gói trả phí của GitHub.)

**Bật tự động deploy ở cấp repo** (Settings → Secrets and variables → Actions → Variables → New repository variable):

- `STAGING_ENABLED` = `true`
- `PRODUCTION_ENABLED` = `true`

Chưa đặt biến thì workflow vẫn dựng, đẩy hoặc gắn tag image nhưng bỏ qua bước cập nhật máy chủ.

Image nằm ở `ghcr.io/<chủ-repo>/mego-<dịch-vụ>:<tag>`. Lần đầu đẩy, nếu máy chủ không kéo được image, vào **Packages → từng package → Package settings** và cho repo này quyền đọc.

**Bảo vệ tag phát hành** (khuyến nghị): Settings → Rules → Rulesets, chặn xóa và ghi đè tag `v*`, chỉ cho người có quyền tạo tag.

## Phát hành lên production

1. Để thay đổi chạy ở staging một thời gian và kiểm tra tay các luồng chính.
2. Gắn tag đúng commit đã chạy tốt ở staging (xem `.deployed_tag` trên staging hoặc tab Actions):
   ```
   git tag v1.2.0 <mã-commit>
   git push origin v1.2.0
   ```
3. Workflow **Deploy production** chạy: kiểm tra phiên bản → gắn tag cho image → chờ người duyệt → sao lưu → cập nhật → kiểm tra từ bên ngoài.

Workflow từ chối phát hành khi: tag không dạng `vX.Y.Z`; commit không nằm trên `main`; commit chưa có lần chạy CI đạt; chưa có image của commit đó (nghĩa là staging chưa dựng xong).

## Quay lui

- **Tự động**: cập nhật lỗi (container không khỏe trong 7 phút) thì `deploy.sh` tự quay về bản trước và workflow báo đỏ.
- **Quay về một phiên bản cũ**: Actions → Deploy production → Run workflow → nhập phiên bản cũ (ví dụ `v1.1.0`). Quy trình y hệt, gồm cả sao lưu trước khi đổi.
- **Quay lui chỉ đổi mã, không đổi schema** (xem phần "Schema cơ sở dữ liệu"). Nếu bản mới đã thay đổi dữ liệu theo cách bản cũ không đọc được, cần khôi phục từ sao lưu.

## Khôi phục dữ liệu từ sao lưu

Mỗi lần sao lưu tạo thư mục `backups/<ngày-giờ>/` gồm `mariadb.sql.gz`, `postgres.sql.gz`, `mongo.archive.gz`, `uploads.tar.gz` và `SHA256SUMS`. Trước mỗi lần deploy production cũng có một bản.

```
cd /opt/mego/production
DEPLOY_ENV=production bash backup.sh                       # sao lưu hiện trạng trước, nếu chưa chắc
ls backups                                                 # chọn bản cần khôi phục
DEPLOY_ENV=production bash restore.sh backups/<ngày-giờ> --yes
```

`restore.sh` **ghi đè toàn bộ dữ liệu** của môi trường. Nó kiểm tra checksum, dừng core/ai/tracking/gateway trong lúc khôi phục rồi bật lại. Không có `--yes` thì chỉ in cảnh báo. Sau khi chạy, chờ các container báo khỏe (`docker compose -p mego-production ps`).

**Hãy thử khôi phục một lần trên staging trước khi cần đến nó thật**: sao lưu, đổi hoặc xóa vài dữ liệu, khôi phục, rồi kiểm tra dữ liệu đã trở lại.

## Vận hành hằng ngày

- **Xem trạng thái**: `docker compose -p mego-production --env-file .env -f docker-compose.prod.yml ps` trong thư mục môi trường (cần `IMAGE_PREFIX` và `IMAGE_TAG` trong môi trường shell, hoặc dùng `docker ps` cho nhanh).
- **Bản đang chạy**: `cat .deployed_tag`; lịch sử: `cat .deploy_history`.
- **Triển khai lại staging tay**: Actions → Deploy staging → Run workflow.
- **RabbitMQ management, DB**: không mở ra ngoài. Truy cập qua đường hầm SSH, ví dụ `ssh -L 15672:localhost:15672 ...` kèm `docker exec`.

## Schema cơ sở dữ liệu (Flyway)

Staging và production chạy core với profile `prod`: schema chỉ đổi qua các file migration ở `core-business-service/src/main/resources/db/migration/`, còn Hibernate chỉ **kiểm tra** entity khớp schema (`ddl-auto=validate`) và từ chối khởi động nếu lệch. Máy dev vẫn dùng `ddl-auto=update` như cũ.

- **Khi đổi entity**, thêm một file `V<số>__<mô-tả>.sql` mới (hướng dẫn trong `db/migration/README.md`). Quên migration thì job CI **Migration khớp entity (MariaDB)** đỏ, báo rõ cột hay bảng nào thiếu. Không sửa file migration đã merge.
- **Lần đầu trên CSDL trống**, Flyway chạy `V1__baseline_schema.sql` (schema gốc). **Lần đầu trên CSDL đã có sẵn** (do `ddl-auto=update` tạo trước đây), Flyway nhận nó là phiên bản 1 và chỉ áp các migration từ V2 trở đi. Cả hai trường hợp đã được thử trên MariaDB thật.
- **Quay lui chỉ đổi mã, không đổi schema.** Chỉ an toàn khi migration chỉ **thêm** cột hay bảng. Xóa hoặc đổi tên cột phải chia nhiều bản phát hành (xem `db/migration/README.md`) và cần bản sao lưu đã kiểm tra.

## Giám sát và cảnh báo

Ba lớp, độc lập nhau:

1. **Health check từ bên ngoài** (`health-check.yml`, mỗi 15 phút): gọi trang chủ và `/api/destinations`. Lỗi thì mở Issue nhãn `incident` (và gửi webhook nếu có); hết lỗi thì đóng Issue. Vẫn báo được khi cả máy chủ chết. Cấu hình ở **cấp repo** (Settings → Secrets and variables → Actions): biến `HEALTHCHECK_STAGING_URL`, `HEALTHCHECK_PRODUCTION_URL`, secret tùy chọn `ALERT_WEBHOOK_URL`. Không dùng biến của Environment vì job theo lịch sẽ bị chặn chờ người duyệt. GitHub tự tắt workflow theo lịch sau 60 ngày repo không có hoạt động.
2. **Giám sát trên máy chủ** (`monitor.sh`, mỗi 5 phút): xem bước 9 phần chuẩn bị máy chủ.
3. **Log**: Docker giữ tối đa 5 file 10 MB cho mỗi container. Xem bằng `docker logs <container>`; mỗi dòng log có `[req:<mã>]` để truy vết một yêu cầu qua các dịch vụ.

Chưa có thu thập số liệu theo thời gian (Prometheus, Grafana). Khi cần xem xu hướng tải, bộ nhớ, thời gian phản hồi thì thêm sau.
