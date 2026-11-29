#!/usr/bin/env bash
# ==============================================================================
# MEGO: mở một đường link HTTPS công khai tới backend đang chạy trên máy bạn (cổng API gateway 8080),
# để giao diện đặt trên Vercel (hoặc bất kỳ ai) gọi được. Chạy ở FOREGROUND, giữ cửa sổ mở; Ctrl+C để đóng link.
#
#   bash scripts/start-tunnel.sh [cổng=8080] [cách=auto|cloudflared|ngrok|ssh]
#
# Cách:
#   cloudflared  Cloudflare Quick Tunnel, không cần tài khoản (cần cài cloudflared). Link dạng https://xxx.trycloudflare.com
#   ngrok        cần tài khoản ngrok miễn phí và đã chạy `ngrok config add-authtoken ...`. Bản miễn phí có trang cảnh báo trình duyệt
#   ssh          localhost.run qua ssh có sẵn của hệ điều hành, không cài thêm, không tài khoản. Link dạng https://xxx.app.lhr.life (tên miền tự đổi sau một thời gian)
#   auto         thử theo thứ tự: cloudflared, ngrok (nếu đã có token), ssh
# Link ĐỔI mỗi lần chạy, và chỉ sống khi máy bạn bật và cửa sổ này còn mở. Mọi người có link đều vào được hệ thống của bạn.
# Link được ghi vào file .tunnel_url (thư mục gốc repo) để scripts/deploy-vercel.sh dùng.
# ==============================================================================
set -Eeuo pipefail

PORT="${1:-8080}"
PROVIDER="${2:-auto}"
REPO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
URL_FILE="$REPO_DIR/.tunnel_url"
LOG="$(mktemp)"
rm -f "$URL_FILE"

die() { printf '[tunnel] LỖI: %s\n' "$*" >&2; exit 1; }
log() { printf '[tunnel] %s\n' "$*"; }

curl -fsS --max-time 5 -o /dev/null "http://127.0.0.1:$PORT/actuator/health" 2>/dev/null \
  || log "CHÚ Ý: chưa thấy dịch vụ trả lời ở http://127.0.0.1:$PORT (stack đã chạy chưa?)"

pick_provider() {
  if [ "$PROVIDER" != auto ]; then printf '%s' "$PROVIDER"; return; fi
  if command -v cloudflared >/dev/null 2>&1; then printf 'cloudflared'; return; fi
  if command -v ngrok >/dev/null 2>&1 && ngrok config check >/dev/null 2>&1 && grep -qs authtoken "$(ngrok config check 2>/dev/null | awk '/Valid configuration file at/ {print $NF}')" 2>/dev/null; then
    printf 'ngrok'; return
  fi
  printf 'ssh'
}
PROVIDER="$(pick_provider)"
log "Cách mở link: $PROVIDER, trỏ tới cổng $PORT"

# Chờ trong tối đa ~60 giây tới khi log có địa chỉ https, rồi ghi ra file và in lên màn hình
announce() {
  local regex="$1" i url
  for i in $(seq 1 60); do
    url="$(grep -aoE "$regex" "$LOG" | head -n1 || true)"
    if [ -n "$url" ]; then
      printf '%s' "$url" > "$URL_FILE"
      printf '\n========================================================\n LINK CÔNG KHAI: %s\n========================================================\n' "$url"
      printf ' Giữ cửa sổ này mở. Bước tiếp theo: bash scripts/deploy-vercel.sh %s\n\n' "$url"
      return 0
    fi
    sleep 1
  done
  return 1
}

cleanup() { [ -z "${TUNNEL_PID:-}" ] || kill "$TUNNEL_PID" 2>/dev/null || true; rm -f "$URL_FILE"; }
trap cleanup EXIT INT TERM

case "$PROVIDER" in
  cloudflared)
    command -v cloudflared >/dev/null 2>&1 || die "Không thấy cloudflared"
    cloudflared tunnel --no-autoupdate --url "http://localhost:$PORT" >"$LOG" 2>&1 &
    TUNNEL_PID=$!
    announce 'https://[a-z0-9-]+\.trycloudflare\.com' || die "Không lấy được link từ cloudflared; xem $LOG"
    ;;
  ngrok)
    command -v ngrok >/dev/null 2>&1 || die "Không thấy ngrok"
    ngrok http "$PORT" --log=stdout >"$LOG" 2>&1 &
    TUNNEL_PID=$!
    announce 'https://[a-z0-9.-]+\.ngrok(-free)?\.(app|dev|io)' || die "Không lấy được link từ ngrok (đã đăng nhập chưa?); xem $LOG"
    ;;
  ssh)
    command -v ssh >/dev/null 2>&1 || die "Không thấy ssh"
    ssh -o StrictHostKeyChecking=accept-new -o ServerAliveInterval=30 -o ExitOnForwardFailure=yes \
      -R "80:localhost:$PORT" nokey@localhost.run >"$LOG" 2>&1 &
    TUNNEL_PID=$!
    announce 'https://[a-z0-9.-]+\.lhr\.life' || die "Không lấy được link từ localhost.run; xem $LOG"
    ;;
  *) die "Cách không hợp lệ: $PROVIDER (cloudflared, ngrok, ssh, auto)" ;;
esac

# Giữ tiến trình sống tới khi tunnel tự đóng hoặc Ctrl+C
wait "$TUNNEL_PID" || true
log "Link đã đóng."
