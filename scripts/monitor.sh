#!/usr/bin/env bash
# ==============================================================================
# MEGO: giám sát một môi trường ngay trên máy chủ và gửi cảnh báo khi có vấn đề.
# Chạy từ cron mỗi 5 phút, trong thư mục môi trường (vd /opt/mego/production):
#   */5 * * * * cd /opt/mego/production && DEPLOY_ENV=production bash monitor.sh >> monitor.log 2>&1
#
# Kiểm tra:
#   1. Mỗi dịch vụ (10 container) có đang chạy và báo khỏe không; có khởi động lại liên tục (lỗi lặp) không.
#   2. Ổ đĩa còn đủ chỗ (thư mục môi trường và /var/lib/docker).
#   3. Bản sao lưu mới nhất không quá cũ.
#   4. Nếu đã cấu hình sao lưu ra ngoài (OFFSITE_*): lần chép gần nhất không quá cũ.
#
# Cảnh báo chỉ gửi khi trạng thái ĐỔI (có vấn đề mới, đã phục hồi) hoặc vấn đề kéo dài quá MONITOR_REPEAT_HOURS,
# để không bị quấy rối mỗi 5 phút. Gửi qua webhook ALERT_WEBHOOK_URL (Slack, Discord hoặc nơi nhận JSON có trường
# "text"/"content"); chưa đặt thì chỉ in ra (cron có thể gửi thư nếu đặt MAILTO).
# Chưa gửi được thì lần chạy sau thử lại, trạng thái không bị coi là đã báo.
#
# Cấu hình (biến môi trường hoặc khóa trong .env của môi trường):
#   ALERT_WEBHOOK_URL, MONITOR_DISK_MIN_FREE_PERCENT (15), MONITOR_BACKUP_MAX_AGE_HOURS (30),
#   MONITOR_OFFSITE_MAX_AGE_HOURS (30), MONITOR_REPEAT_HOURS (6)
# Mã thoát: 0 = ổn, 1 = có vấn đề.
# ==============================================================================
set -Eeuo pipefail

log() { printf '[monitor %s] %s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$*"; }
die() { log "LỖI: $*" >&2; exit 2; }

: "${DEPLOY_ENV:?Thiếu DEPLOY_ENV (staging hoặc production)}"
case "$DEPLOY_ENV" in
  staging | production) ;;
  *) die "DEPLOY_ENV phải là staging hoặc production, nhận được: $DEPLOY_ENV" ;;
esac

DEPLOY_DIR="${DEPLOY_DIR:-$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)}"
PROJECT="${COMPOSE_PROJECT:-mego-${DEPLOY_ENV}}"
cd "$DEPLOY_DIR"

dotenv_get() {
  [ -f .env ] || return 0
  grep -E "^$1=" .env | tail -n1 | cut -d= -f2- || true
}
cfg() { # cfg TÊN MẶC_ĐỊNH
  local v="${!1:-}"
  [ -n "$v" ] || v="$(dotenv_get "$1")"
  printf '%s' "${v:-$2}"
}
WEBHOOK="$(cfg ALERT_WEBHOOK_URL '')"
DISK_MIN_FREE="$(cfg MONITOR_DISK_MIN_FREE_PERCENT 15)"
BACKUP_MAX_AGE_H="$(cfg MONITOR_BACKUP_MAX_AGE_HOURS 30)"
OFFSITE_MAX_AGE_H="$(cfg MONITOR_OFFSITE_MAX_AGE_HOURS 30)"
REPEAT_H="$(cfg MONITOR_REPEAT_HOURS 6)"
BACKUP_ROOT="${BACKUP_ROOT:-$DEPLOY_DIR/backups}"
STATE_DIR=".monitor_state"
mkdir -p "$STATE_DIR"

SERVICES=(mariadb postgres-ai redis mongodb rabbitmq core-business-service tracking-service ai-service api-gateway frontend)
problems=()
now="$(date +%s)"

cid() {
  docker ps -aq --filter "label=com.docker.compose.project=$PROJECT" --filter "label=com.docker.compose.service=$1" | head -n1
}

# ── 1. Dịch vụ ──────────────────────────────────────────────────────────────
for svc in "${SERVICES[@]}"; do
  id="$(cid "$svc")"
  if [ -z "$id" ]; then
    problems+=("Dịch vụ $svc không tồn tại (đã bị xóa hoặc chưa từng chạy)")
    continue
  fi
  state="$(docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' "$id")"
  case "$state" in
    healthy | running) ;;
    *) problems+=("Dịch vụ $svc không khỏe (trạng thái: $state)") ;;
  esac
  restarts="$(docker inspect -f '{{.RestartCount}}' "$id")"
  prev_file="$STATE_DIR/restarts.$svc"
  if [ -f "$prev_file" ]; then
    prev="$(cat "$prev_file")"
    if [ "$restarts" -gt "$prev" ]; then
      problems+=("Dịch vụ $svc tự khởi động lại $((restarts - prev)) lần kể từ lần kiểm tra trước (có thể đang lỗi lặp)")
    fi
  fi
  printf '%s' "$restarts" > "$prev_file"
done

# ── 2. Ổ đĩa ────────────────────────────────────────────────────────────────
check_disk() { # check_disk ĐƯỜNG_DẪN NHÃN
  local used free
  used="$(df -P "$1" 2>/dev/null | awk 'NR==2 {gsub("%","",$5); print $5}')"
  [ -n "$used" ] || return 0
  free=$((100 - used))
  if [ "$free" -lt "$DISK_MIN_FREE" ]; then
    problems+=("Ổ đĩa $2 chỉ còn ${free}% trống (ngưỡng ${DISK_MIN_FREE}%)")
  fi
}
check_disk "$DEPLOY_DIR" "chứa $DEPLOY_DIR"
if [ -d /var/lib/docker ]; then check_disk /var/lib/docker "chứa dữ liệu Docker"; fi

# ── 3. Sao lưu ──────────────────────────────────────────────────────────────
newest_backup="$(find "$BACKUP_ROOT" -mindepth 1 -maxdepth 1 -type d -name '20[0-9][0-9][0-9][0-9][0-9][0-9]-[0-9][0-9][0-9][0-9][0-9][0-9]' 2>/dev/null | sort | tail -n1 || true)"
if [ -z "$newest_backup" ]; then
  problems+=("Chưa có bản sao lưu nào trong $BACKUP_ROOT")
else
  age_h=$(((now - $(stat -c %Y "$newest_backup")) / 3600))
  if [ "$age_h" -gt "$BACKUP_MAX_AGE_H" ]; then
    problems+=("Bản sao lưu mới nhất đã ${age_h} giờ tuổi (ngưỡng ${BACKUP_MAX_AGE_H} giờ): $(basename "$newest_backup")")
  fi
fi

# ── 4. Sao lưu ra ngoài ─────────────────────────────────────────────────────
if [ -n "$(cfg OFFSITE_RCLONE_REMOTE '')$(cfg OFFSITE_RSYNC_TARGET '')$(cfg OFFSITE_DIR '')" ]; then
  if [ -f .offsite_last_ok ]; then
    last_ts="$(cut -d' ' -f1 .offsite_last_ok)"
    off_age_h=$(((now - last_ts) / 3600))
    if [ "$off_age_h" -gt "$OFFSITE_MAX_AGE_H" ]; then
      problems+=("Lần chép sao lưu ra ngoài thành công gần nhất đã ${off_age_h} giờ trước (ngưỡng ${OFFSITE_MAX_AGE_H} giờ)")
    fi
  else
    problems+=("Đã cấu hình sao lưu ra ngoài nhưng chưa lần nào chép thành công")
  fi
fi

# ── Gửi cảnh báo khi trạng thái đổi ─────────────────────────────────────────
json_escape() {
  printf '%s' "$1" | sed -e 's/\\/\\\\/g' -e 's/"/\\"/g' | awk 'BEGIN { ORS = "\\n" } { print }'
}

# 0 = đã gửi hoặc không cần gửi webhook; 1 = gửi lỗi
send() {
  local text="$1" esc
  printf '%s\n' "$text"
  [ -n "$WEBHOOK" ] || return 0
  esc="$(json_escape "$text")"
  # Ghi ra file rồi gửi nguyên byte (--data-binary), không truyền nội dung qua đối số dòng lệnh để tránh sai mã hóa ký tự
  local payload rc=0
  payload="$(mktemp)"
  printf '{"text":"%s","content":"%s"}' "$esc" "$esc" > "$payload"
  curl -fsS --max-time 10 -H 'Content-Type: application/json' --data-binary @"$payload" "$WEBHOOK" >/dev/null || rc=$?
  rm -f "$payload"
  if [ "$rc" -ne 0 ]; then log "Không gửi được webhook (curl mã $rc), sẽ thử lại lần sau"; return 1; fi
}

prev_status="$(cat "$STATE_DIR/status" 2>/dev/null || echo ok)"
host="$(hostname)"

if [ "${#problems[@]}" -eq 0 ]; then
  log "Mọi thứ ổn ($DEPLOY_ENV)"
  if [ "$prev_status" != ok ]; then
    if send "[MEGO $DEPLOY_ENV @ $host] Đã phục hồi: không còn vấn đề nào."; then
      printf 'ok' > "$STATE_DIR/status"
    fi
  fi
  exit 0
fi

sig="$(printf '%s\n' "${problems[@]}" | sort | sha256sum | cut -d' ' -f1)"
last_alert="$(cat "$STATE_DIR/last_alert_ts" 2>/dev/null || echo 0)"
should_send=false
if [ "$prev_status" != "$sig" ]; then should_send=true; fi
if [ $((now - last_alert)) -ge $((REPEAT_H * 3600)) ]; then should_send=true; fi

body="[MEGO $DEPLOY_ENV @ $host] CÓ VẤN ĐỀ (${#problems[@]}):"
for p in "${problems[@]}"; do body="$body"$'\n'"- $p"; done

if [ "$should_send" = true ]; then
  if send "$body"; then
    printf '%s' "$sig" > "$STATE_DIR/status"
    printf '%s' "$now" > "$STATE_DIR/last_alert_ts"
  fi
else
  log "Vẫn còn ${#problems[@]} vấn đề đã báo trước đó (chưa tới hạn nhắc lại)"
fi
exit 1
