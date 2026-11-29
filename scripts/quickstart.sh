#!/usr/bin/env bash
# ==============================================================================
# MEGO: từ một máy chủ Linux TRẮNG đến một đường link HTTPS công khai, bằng một lệnh.
# Dùng cho bản thử nghiệm nhiều người truy cập (ví dụ 10 máy) trước khi lên quy mô lớn.
# Không cần GitHub Actions hay registry: dựng image ngay trên máy chủ từ mã nguồn.
#
# Cách dùng (Ubuntu hoặc Debian, chạy bằng root/sudo, từ thư mục mã nguồn đã clone):
#   sudo bash scripts/quickstart.sh            # lần đầu: cài đặt, dựng, chạy, in link và tài khoản mẫu
#   sudo bash scripts/quickstart.sh update     # lấy mã mới, dựng lại, cập nhật (sao lưu trước, lỗi tự quay lui)
#   sudo bash scripts/quickstart.sh status     # xem tình trạng
#
# Script làm: cài Docker, tạo swap nếu thiếu RAM, tạo .env với bí mật ngẫu nhiên, dựng 5 image, chạy 10 container,
# đặt Caddy (HTTPS tự động) phía trước, mở tường lửa cổng 22/80/443, đặt cron sao lưu và giám sát.
#
# Tùy chọn (biến môi trường):
#   MEGO_DOMAIN             tên miền trỏ về máy chủ (vd mego.example.com). Bỏ trống: dùng <IP>.sslip.io, không cần mua tên miền
#   EXTRA_CORS_ORIGINS      địa chỉ web khác được gọi API, cách nhau dấu phẩy (vd giao diện trên Vercel: https://mego-test.vercel.app).
#                           Áp dụng cả khi cài lần đầu lẫn khi update (thêm vào, không xóa địa chỉ đã có)
#   MEGO_ENV                production (mặc định) hoặc staging
#   MEGO_DIR                thư mục cài đặt, mặc định /opt/mego/<MEGO_ENV>
#   MEGO_FRONTEND_PORT      cổng nội bộ của frontend, mặc định 5174
#   SEED_DEMO_DATA          true (mặc định ở đây) tạo tài khoản và khách sạn mẫu để thử; false khi nhập dữ liệu thật
#   SEED_DEMO_PASSWORD      tùy chọn: mật khẩu chung thay cho mật khẩu mẫu quen thuộc
#   BOOTSTRAP_ADMIN_EMAIL, BOOTSTRAP_ADMIN_PASSWORD   quản trị viên đầu tiên (mật khẩu từ 12 ký tự)
#   MAIL_HOST, MAIL_PORT, MAIL_USERNAME, MAIL_PASSWORD, MAIL_SMTP_AUTH, MAIL_SMTP_STARTTLS   SMTP thật để gửi OTP đăng ký
#   GEMINI_API_KEY          bật chatbot AI
#   ALERT_WEBHOOK_URL       nhận cảnh báo (Slack, Discord)
# Thử trên máy không phải máy chủ: QUICKSTART_SKIP_SYSTEM=true (bỏ qua cài đặt hệ thống, Caddy, tường lửa, cron).
# ==============================================================================
set -Eeuo pipefail

log() { printf '[quickstart %s] %s\n' "$(date '+%H:%M:%S')" "$*"; }
warn() { printf '[quickstart %s] CHÚ Ý: %s\n' "$(date '+%H:%M:%S')" "$*" >&2; }
die() { printf '[quickstart %s] LỖI: %s\n' "$(date '+%H:%M:%S')" "$*" >&2; exit 1; }

CMD="${1:-install}"
REPO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SKIP_SYSTEM="${QUICKSTART_SKIP_SYSTEM:-false}"
SKIP_GIT="${QUICKSTART_SKIP_GIT:-false}"
MEGO_ENV="${MEGO_ENV:-production}"
case "$MEGO_ENV" in
  staging | production) ;;
  *) die "MEGO_ENV phải là staging hoặc production" ;;
esac
MEGO_DIR="${MEGO_DIR:-/opt/mego/$MEGO_ENV}"
PORT="${MEGO_FRONTEND_PORT:-5174}"
SERVICES=(core-business-service api-gateway ai-service tracking-service frontend)
IMAGE_PREFIX="mego-local/mego-"

rand() { head -c 64 /dev/urandom | base64 | tr -d '/+=\n' | cut -c1-"${1:-40}"; }

# ── Kiểm tra trước khi làm ──────────────────────────────────────────────────
preflight() {
  [ -f "$REPO_DIR/infrastructure/docker-compose.prod.yml" ] || die "Hãy chạy từ thư mục mã nguồn MEGO (không thấy infrastructure/docker-compose.prod.yml)"
  if [ "$SKIP_SYSTEM" != true ]; then
    [ "$(id -u)" -eq 0 ] || die "Cần quyền root: chạy bằng sudo"
    command -v apt-get >/dev/null 2>&1 || die "Script này hỗ trợ Ubuntu/Debian (cần apt-get). Hệ điều hành khác: dùng .github/DEPLOY.md"
    local ram_mb disk_gb
    ram_mb="$(awk '/MemTotal/ {print int($2/1024)}' /proc/meminfo)"
    disk_gb="$(df -Pk / | awk 'NR==2 {print int($4/1024/1024)}')"
    if [ "$ram_mb" -lt 3000 ] && [ "${MEGO_FORCE:-false}" != true ]; then
      die "Máy chủ chỉ có ${ram_mb} MB RAM, cần tối thiểu khoảng 4 GB (MEGO_FORCE=true để bỏ qua)"
    fi
    if [ "$disk_gb" -lt 15 ] && [ "${MEGO_FORCE:-false}" != true ]; then
      die "Ổ đĩa chỉ còn ${disk_gb} GB trống, cần tối thiểu 15 GB (MEGO_FORCE=true để bỏ qua)"
    fi
  fi
}

# ── Cài đặt hệ thống ────────────────────────────────────────────────────────
ensure_swap() {
  local ram_mb
  ram_mb="$(awk '/MemTotal/ {print int($2/1024)}' /proc/meminfo)"
  if [ "$ram_mb" -ge 6000 ] || [ -n "$(swapon --show --noheadings 2>/dev/null)" ]; then return 0; fi
  log "RAM ${ram_mb} MB và chưa có swap: tạo swap 4 GB để dựng image không bị hết bộ nhớ"
  fallocate -l 4G /swapfile && chmod 600 /swapfile && mkswap /swapfile >/dev/null && swapon /swapfile
  grep -q '^/swapfile ' /etc/fstab || echo '/swapfile none swap sw 0 0' >> /etc/fstab
}

ensure_docker() {
  if ! command -v docker >/dev/null 2>&1; then
    log "Cài Docker (script chính thức get.docker.com)"
    command -v curl >/dev/null 2>&1 || { apt-get update -qq && apt-get install -y -qq curl ca-certificates; }
    curl -fsSL https://get.docker.com | sh
  fi
  systemctl enable --now docker >/dev/null 2>&1 || true
  docker compose version >/dev/null 2>&1 || die "Thiếu Docker Compose plugin (docker compose). Cài theo hướng dẫn của Docker rồi chạy lại."
}

ensure_firewall() {
  # Máy Ubuntu của Oracle Cloud có sẵn luật iptables chặn mọi cổng trừ 22 (dòng REJECT trong chuỗi INPUT) và không dùng ufw.
  # Bật ufw chồng lên đó dễ xung đột, nên ở trường hợp này chỉ thêm luật cho phép 80/443 vào iptables và lưu lại.
  if command -v iptables >/dev/null 2>&1 && iptables -S INPUT 2>/dev/null | grep -q -- '-j REJECT' \
    && ! { command -v ufw >/dev/null 2>&1 && ufw status 2>/dev/null | grep -q 'Status: active'; }; then
    local p
    for p in 80 443; do
      iptables -C INPUT -p tcp --dport "$p" -m conntrack --ctstate NEW -j ACCEPT 2>/dev/null \
        || iptables -I INPUT 1 -p tcp --dport "$p" -m conntrack --ctstate NEW -j ACCEPT
    done
    if command -v netfilter-persistent >/dev/null 2>&1; then
      netfilter-persistent save >/dev/null 2>&1 || warn "Không lưu được luật iptables; sau khi khởi động lại máy hãy chạy lại quickstart"
    fi
    log "Tường lửa (iptables có sẵn, như máy Oracle Cloud): đã mở cổng 80, 443. Nhớ mở thêm 80/443 trong Security List của nhà cung cấp."
    return 0
  fi
  if ! command -v ufw >/dev/null 2>&1; then
    log "Không có ufw: bỏ qua tường lửa (hãy chắc nhà cung cấp chỉ mở cổng 22, 80, 443)"
    return 0
  fi
  local ssh_port
  ssh_port="$(sshd -T 2>/dev/null | awk '$1 == "port" {print $2; exit}')"
  ssh_port="${ssh_port:-22}"
  log "Tường lửa: cho phép SSH (cổng $ssh_port), 80, 443"
  ufw allow "$ssh_port/tcp" >/dev/null
  ufw allow 80/tcp >/dev/null
  ufw allow 443/tcp >/dev/null
  ufw --force enable >/dev/null
}

# ── Tên miền ────────────────────────────────────────────────────────────────
detect_domain() {
  if [ -n "${MEGO_DOMAIN:-}" ]; then printf '%s' "$MEGO_DOMAIN"; return 0; fi
  local ip
  ip="$(curl -4 -fsS --max-time 8 https://api.ipify.org 2>/dev/null || true)"
  [ -n "$ip" ] || die "Không tự xác định được IP công khai. Đặt MEGO_DOMAIN=ten-mien.cua.ban rồi chạy lại."
  printf '%s.sslip.io' "${ip//./-}"
}

# ── .env ────────────────────────────────────────────────────────────────────
write_env() {
  local domain="$1" url scheme="https"
  [ "$SKIP_SYSTEM" != true ] || scheme="http"
  url="$scheme://$domain"
  if [ -f "$MEGO_DIR/.env" ]; then
    log "Giữ nguyên $MEGO_DIR/.env đã có (không tạo lại bí mật)"
    return 0
  fi
  log "Tạo $MEGO_DIR/.env với bí mật ngẫu nhiên"
  umask 077
  cat > "$MEGO_DIR/.env" <<EOF
# Sinh bởi scripts/quickstart.sh lúc $(date '+%Y-%m-%d %H:%M:%S'). Giữ kín, không commit.
DB_NAME=mego_hotel_system
DB_USERNAME=root
DB_PASSWORD=$(rand 40)
AI_DB_NAME=mego_ai_db
AI_DB_USER=mego_ai
AI_DB_PASSWORD=$(rand 40)
MONGODB_URI=mongodb://mongodb:27017/mego_tracking
RABBITMQ_USERNAME=mego
RABBITMQ_PASSWORD=$(rand 40)

JWT_SECRET=$(rand 64)
INTERNAL_API_TOKEN=$(rand 48)

APP_CORS_ALLOWED_ORIGINS=$url
APP_FRONTEND_URL=$url
FRONTEND_BIND=127.0.0.1:$PORT

MAIL_HOST=${MAIL_HOST:-localhost}
MAIL_PORT=${MAIL_PORT:-25}
MAIL_USERNAME=${MAIL_USERNAME:-}
MAIL_PASSWORD=${MAIL_PASSWORD:-}
MAIL_SMTP_AUTH=${MAIL_SMTP_AUTH:-false}
MAIL_SMTP_STARTTLS=${MAIL_SMTP_STARTTLS:-false}

GEMINI_API_KEY=${GEMINI_API_KEY:-}
AI_BACKFILL_THROTTLE_MS=250

# Dữ liệu mẫu: tài khoản khách/đối tác/quản trị và khách sạn demo (xem cuối quickstart). Đặt false khi nhập dữ liệu thật.
SEED_DEMO_DATA=${SEED_DEMO_DATA:-true}
SEED_DEMO_PASSWORD=${SEED_DEMO_PASSWORD:-}
BOOTSTRAP_ADMIN_EMAIL=${BOOTSTRAP_ADMIN_EMAIL:-}
BOOTSTRAP_ADMIN_PASSWORD=${BOOTSTRAP_ADMIN_PASSWORD:-}

ALERT_WEBHOOK_URL=${ALERT_WEBHOOK_URL:-}
APP_TIMEZONE=Asia/Ho_Chi_Minh
EOF
  chmod 600 "$MEGO_DIR/.env"
}

# Thêm EXTRA_CORS_ORIGINS vào APP_CORS_ALLOWED_ORIGINS trong .env (không trùng, không xóa địa chỉ đã có)
merge_cors() {
  [ -n "${EXTRA_CORS_ORIGINS:-}" ] || return 0
  local cur new o
  cur="$(grep -E '^APP_CORS_ALLOWED_ORIGINS=' "$MEGO_DIR/.env" | tail -n1 | cut -d= -f2- | tr -d '\r')"
  new="$cur"
  IFS=',' read -r -a extra <<< "$EXTRA_CORS_ORIGINS"
  for o in "${extra[@]}"; do
    o="${o%/}"
    [[ "$o" =~ ^https?://[A-Za-z0-9.:-]+$ ]] || die "EXTRA_CORS_ORIGINS có địa chỉ không hợp lệ: $o"
    case ",$new," in *",$o,"*) ;; *) new="${new:+$new,}$o" ;; esac
  done
  if [ "$new" != "$cur" ]; then
    sed -i "s|^APP_CORS_ALLOWED_ORIGINS=.*|APP_CORS_ALLOWED_ORIGINS=$new|" "$MEGO_DIR/.env"
    log "CORS: thêm $EXTRA_CORS_ORIGINS"
  fi
}

install_files() {
  mkdir -p "$MEGO_DIR"
  install -m 644 "$REPO_DIR/infrastructure/docker-compose.prod.yml" "$MEGO_DIR/"
  local f
  for f in deploy.sh backup.sh backup-offsite.sh restore.sh monitor.sh; do
    install -m 755 "$REPO_DIR/scripts/$f" "$MEGO_DIR/"
  done
}

# ── Dựng image ngay trên máy ────────────────────────────────────────────────
BUILT_TAG=""
build_images() {
  local tag svc
  tag="$(git -C "$REPO_DIR" rev-parse --short=12 HEAD 2>/dev/null || echo manual)"
  # Cây làm việc có thay đổi chưa commit: thêm giờ để mỗi lần dựng có tag riêng, quay lui mới đúng bản
  if [ -n "$(git -C "$REPO_DIR" status --porcelain 2>/dev/null || true)" ]; then tag="${tag}-$(date +%H%M%S)"; fi
  for svc in "${SERVICES[@]}"; do
    log "Dựng image $svc (lần đầu mất vài phút)"
    docker build -q -t "${IMAGE_PREFIX}${svc}:${tag}" "$REPO_DIR/$svc" >/dev/null
  done
  BUILT_TAG="$tag"
}

run_deploy() {
  log "Cập nhật container (sao lưu trước nếu đã có dữ liệu, lỗi thì tự quay lui)"
  (cd "$MEGO_DIR" && DEPLOY_ENV="$MEGO_ENV" IMAGE_PREFIX="$IMAGE_PREFIX" IMAGE_TAG="$BUILT_TAG" \
    SKIP_PULL=true BACKUP_BEFORE_DEPLOY=true bash deploy.sh)
}

# ── Caddy (HTTPS) chạy trong Docker ─────────────────────────────────────────
setup_caddy() {
  local domain="$1"
  cat > "$MEGO_DIR/Caddyfile" <<EOF
$domain {
	request_body {
		max_size 130MB
	}
	reverse_proxy 127.0.0.1:$PORT
}
EOF
  if docker inspect mego-caddy >/dev/null 2>&1; then
    log "Nạp lại cấu hình Caddy"
    docker exec mego-caddy caddy reload --config /etc/caddy/Caddyfile
    return 0
  fi
  if ss -ltn 2>/dev/null | awk '{print $4}' | grep -qE ':(80|443)$'; then
    die "Cổng 80 hoặc 443 đang được chương trình khác dùng. Hãy dừng nó (hoặc tự cấu hình HTTPS theo .github/DEPLOY.md)."
  fi
  log "Chạy Caddy (tự cấp chứng chỉ HTTPS cho $domain)"
  docker run -d --name mego-caddy --restart unless-stopped --network host \
    -v "$MEGO_DIR/Caddyfile:/etc/caddy/Caddyfile:ro" -v mego_caddy_data:/data -v mego_caddy_config:/config \
    caddy:2-alpine >/dev/null
}

install_cron() {
  local marker="# mego-$MEGO_ENV" current
  current="$(crontab -l 2>/dev/null | grep -v "$marker" || true)"
  {
    [ -z "$current" ] || printf '%s\n' "$current"
    printf '17 3 * * * cd %s && DEPLOY_ENV=%s bash backup.sh >> backup.log 2>&1 %s\n' "$MEGO_DIR" "$MEGO_ENV" "$marker"
    printf '*/5 * * * * cd %s && DEPLOY_ENV=%s bash monitor.sh >> monitor.log 2>&1 %s\n' "$MEGO_DIR" "$MEGO_ENV" "$marker"
  } | crontab -
  log "Đã đặt cron: sao lưu 03:17 mỗi ngày, giám sát mỗi 5 phút"
}

wait_for_url() {
  local base="$1" i
  log "Chờ $base trả lời (lần đầu có thể mất 1 đến 2 phút để cấp chứng chỉ HTTPS)"
  for i in $(seq 1 40); do
    if curl -fsS --max-time 10 -o /dev/null "$base/api/destinations" 2>/dev/null; then return 0; fi
    sleep 5
  done
  return 1
}

env_value() { grep -E "^$1=" "$MEGO_DIR/.env" | tail -n1 | cut -d= -f2-; }

print_summary() {
  local base="$1" seed pass
  seed="$(env_value SEED_DEMO_DATA)"
  pass="$(env_value SEED_DEMO_PASSWORD)"
  printf '\n==============================================================================\n'
  printf ' MEGO đã chạy: %s\n' "$base"
  printf '==============================================================================\n'
  if [ "$seed" = true ] && [ -z "$pass" ]; then
    cat <<'EOF'
 Tài khoản mẫu (để thử nghiệm; AI CŨNG ĐĂNG NHẬP ĐƯỢC vì mật khẩu công khai):
   Khách     customer@mego.vn            Customer@123
   Khách     khachhang@gmail.com         12345678
   Đối tác   partner@mego.vn             Partner@123       (đã duyệt)
   Đối tác   partner@sunrise-danang.vn   MeGo@2025         (đã duyệt)
   Đối tác   partner.pending@mego.vn     Partner@123       (chờ duyệt)
   Đối tác   partner.rejected@mego.vn    Partner@123       (bị từ chối)
   Quản trị  admin@mego.vn               Admin@123
 Trước khi nhập dữ liệu thật: đặt SEED_DEMO_DATA=false trong .env rồi chạy "update".
EOF
  elif [ "$seed" = true ]; then
    printf ' Tài khoản mẫu có sẵn (khach, doi tac, admin@mego.vn...) với mật khẩu chung bạn đã đặt (SEED_DEMO_PASSWORD).\n'
  else
    printf ' Không có tài khoản mẫu. Quản trị viên: xem BOOTSTRAP_ADMIN_EMAIL trong %s/.env\n' "$MEGO_DIR"
  fi
  if [ "$(env_value MAIL_HOST)" = localhost ]; then
    printf '\n CHÚ Ý: chưa cấu hình SMTP nên email OTP đăng ký KHÔNG được gửi. Người thử hãy dùng tài khoản mẫu ở trên,\n'
    printf ' hoặc đặt MAIL_* trong %s/.env rồi chạy "update". Hướng dẫn: .github/DEPLOY.md\n' "$MEGO_DIR"
  fi
  printf '\n Cập nhật bản mới: sudo bash scripts/quickstart.sh update\n'
  printf ' Xem tình trạng:   sudo bash scripts/quickstart.sh status\n'
  printf ' Bí mật và cấu hình: %s/.env (giữ kín)\n\n' "$MEGO_DIR"
}

# ── Các lệnh ────────────────────────────────────────────────────────────────
cmd_install() {
  preflight
  local domain base
  domain="$(detect_domain)"
  if [ "$SKIP_SYSTEM" != true ]; then
    ensure_swap
    ensure_docker
    ensure_firewall
    getent hosts "$domain" >/dev/null 2>&1 || warn "Tên miền $domain chưa phân giải được: nếu là tên miền riêng, hãy trỏ DNS về IP máy chủ trước, nếu không Caddy sẽ chưa cấp được HTTPS."
  else
    docker version >/dev/null 2>&1 || die "Không thấy Docker"
  fi
  install_files
  write_env "$domain"
  merge_cors
  build_images
  run_deploy
  if [ "$SKIP_SYSTEM" != true ]; then
    setup_caddy "$domain"
    install_cron
    base="https://$domain"
  else
    base="http://127.0.0.1:$PORT"
  fi
  if wait_for_url "$base"; then
    print_summary "$base"
  else
    warn "Chưa truy cập được $base. Kiểm tra: docker ps ; docker logs mego-caddy ; DNS của $domain."
    exit 1
  fi
}

cmd_update() {
  preflight
  [ -f "$MEGO_DIR/.env" ] || die "Chưa cài đặt ($MEGO_DIR/.env không tồn tại). Chạy không tham số để cài lần đầu."
  if [ "$SKIP_GIT" != true ] && git -C "$REPO_DIR" rev-parse --git-dir >/dev/null 2>&1; then
    log "Lấy mã mới (git pull --ff-only)"
    git -C "$REPO_DIR" pull --ff-only
  fi
  install_files
  merge_cors
  build_images
  run_deploy
  log "Cập nhật xong: bản $BUILT_TAG"
}

cmd_status() {
  [ -f "$MEGO_DIR/.env" ] || die "Chưa cài đặt ($MEGO_DIR/.env không tồn tại)"
  printf 'Bản đang chạy: %s\n' "$(cat "$MEGO_DIR/.deployed_tag" 2>/dev/null || echo '?')"
  printf 'Địa chỉ: %s\n\n' "$(env_value APP_FRONTEND_URL)"
  docker ps --filter "label=com.docker.compose.project=mego-$MEGO_ENV" --format 'table {{.Names}}\t{{.Status}}'
  if [ -f "$MEGO_DIR/.offsite_last_ok" ]; then printf '\nSao lưu ra ngoài lần cuối: %s\n' "$(date -d "@$(cut -d' ' -f1 "$MEGO_DIR/.offsite_last_ok")" 2>/dev/null || echo '?')"; fi
  local latest
  latest="$(find "$MEGO_DIR/backups" -mindepth 1 -maxdepth 1 -type d 2>/dev/null | sort | tail -n1 || true)"
  printf 'Sao lưu mới nhất: %s\n' "${latest:-chưa có}"
}

case "$CMD" in
  install) cmd_install ;;
  update) cmd_update ;;
  status) cmd_status ;;
  *) die "Lệnh không hợp lệ: $CMD (install | update | status)" ;;
esac
