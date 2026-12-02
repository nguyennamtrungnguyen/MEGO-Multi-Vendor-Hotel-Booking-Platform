#!/usr/bin/env bash
# ==============================================================================
# MEGO: cập nhật một môi trường (staging hoặc production) lên một IMAGE_TAG mới.
# Chạy TRÊN MÁY CHỦ, trong thư mục môi trường (vd /opt/mego/staging) có sẵn:
#   .env                     bí mật của môi trường (mẫu: infrastructure/.env.prod.example)
#   docker-compose.prod.yml  được workflow chép lên cùng lúc với script này
#
# Việc script làm:
#   1. Khóa để không có hai lần deploy chạy chồng nhau.
#   2. Kéo image mới, cập nhật container.
#   3. Chờ mọi container báo khỏe (healthcheck). Quá hạn hoặc có container lỗi thì
#      quay về bản trước đó và thoát với mã lỗi.
#   4. Thành công thì ghi lại bản đang chạy để lần sau biết đường quay lui.
#
# Biến môi trường:
#   DEPLOY_ENV     (bắt buộc) staging | production, dùng đặt tên project compose
#   IMAGE_PREFIX   (bắt buộc) vd ghcr.io/ten-chu-repo/mego-   (có dấu gạch cuối)
#   IMAGE_TAG      (bắt buộc) vd mã commit hoặc v1.2.3
#   GHCR_USER, GHCR_TOKEN     (tùy chọn) đăng nhập registry để kéo image riêng tư
#   HEALTH_TIMEOUT            (tùy chọn) số giây tối đa chờ khỏe, mặc định 420
#   BACKUP_BEFORE_DEPLOY=true (tùy chọn) chạy backup.sh trước khi cập nhật; sao lưu lỗi thì dừng, không cập nhật
#   SKIP_PULL=true            (tùy chọn) không kéo image, dùng image đã nạp sẵn trên máy (diễn tập)
# ==============================================================================
set -Eeuo pipefail

log() { printf '[deploy %s] %s\n' "$(date '+%H:%M:%S')" "$*"; }
die() { log "LỖI: $*" >&2; exit 1; }

: "${DEPLOY_ENV:?Thiếu DEPLOY_ENV (staging hoặc production)}"
: "${IMAGE_PREFIX:?Thiếu IMAGE_PREFIX}"
: "${IMAGE_TAG:?Thiếu IMAGE_TAG}"

case "$DEPLOY_ENV" in
  staging | production) ;;
  *) die "DEPLOY_ENV phải là staging hoặc production, nhận được: $DEPLOY_ENV" ;;
esac
case "$IMAGE_TAG" in
  *[!A-Za-z0-9._-]* | "") die "IMAGE_TAG chứa ký tự không hợp lệ: $IMAGE_TAG" ;;
esac

DEPLOY_DIR="${DEPLOY_DIR:-$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)}"
PROJECT="${COMPOSE_PROJECT:-mego-${DEPLOY_ENV}}"
COMPOSE_FILE_NAME="${COMPOSE_FILE_NAME:-docker-compose.prod.yml}"
HEALTH_TIMEOUT="${HEALTH_TIMEOUT:-420}"
TAG_FILE=".deployed_tag"
HISTORY_FILE=".deploy_history"

cd "$DEPLOY_DIR"
[ -f .env ] || die "Không thấy $DEPLOY_DIR/.env"
[ -f "$COMPOSE_FILE_NAME" ] || die "Không thấy $DEPLOY_DIR/$COMPOSE_FILE_NAME"

# Một lần deploy tại một thời điểm
exec 9>.deploy.lock
flock -n 9 || die "Đang có lần deploy khác chạy trong $DEPLOY_DIR"

export IMAGE_PREFIX
compose() {
  docker compose -p "$PROJECT" --env-file .env -f "$COMPOSE_FILE_NAME" "$@"
}

LOGGED_IN=false
# cleanup được gọi qua "trap cleanup EXIT" bên dưới; shellcheck không nhận ra nên báo SC2329
# shellcheck disable=SC2329
cleanup() {
  if [ "$LOGGED_IN" = true ]; then docker logout ghcr.io >/dev/null 2>&1 || true; fi
}
trap cleanup EXIT

# 0 = tất cả đã khỏe, 1 = hết thời gian hoặc có container lỗi
wait_healthy() {
  local deadline=$((SECONDS + HEALTH_TIMEOUT))
  while [ "$SECONDS" -lt "$deadline" ]; do
    local ids bad=0 pending=0 id state
    ids="$(compose ps -q)"
    [ -n "$ids" ] || { sleep 3; continue; }
    for id in $ids; do
      state="$(docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' "$id")"
      case "$state" in
        healthy | running) ;;
        unhealthy | exited | dead) bad=1 ;;
        *) pending=1 ;;
      esac
    done
    if [ "$bad" -eq 1 ]; then return 1; fi
    if [ "$pending" -eq 0 ]; then return 0; fi
    sleep 5
  done
  return 1
}

show_status() {
  compose ps --format 'table {{.Service}}\t{{.Status}}' || true
}

show_failing_logs() {
  local svc
  for svc in $(compose ps --format '{{.Service}} {{.Health}}' | awk '$2 != "healthy" {print $1}'); do
    log "--- 60 dòng log cuối của $svc ---"
    compose logs --no-color --tail=60 "$svc" || true
  done
}

PREVIOUS_TAG="$(cat "$TAG_FILE" 2>/dev/null || true)"
log "Môi trường $DEPLOY_ENV ($PROJECT): ${PREVIOUS_TAG:-<chưa có bản nào>} -> $IMAGE_TAG"

if [ -n "${GHCR_TOKEN:-}" ]; then
  printf '%s' "$GHCR_TOKEN" | docker login ghcr.io -u "${GHCR_USER:?Có GHCR_TOKEN thì cần GHCR_USER}" --password-stdin >/dev/null
  LOGGED_IN=true
  unset GHCR_TOKEN
fi

if [ "${BACKUP_BEFORE_DEPLOY:-false}" = true ]; then
  if [ -z "$PREVIOUS_TAG" ]; then
    log "Bỏ qua sao lưu: đây là lần deploy đầu, chưa có dữ liệu"
  elif [ -f ./backup.sh ]; then
    log "Sao lưu trước khi cập nhật"
    DEPLOY_ENV="$DEPLOY_ENV" COMPOSE_PROJECT="$PROJECT" bash ./backup.sh || die "Sao lưu thất bại, dừng deploy (hệ thống vẫn chạy bản cũ)"
  else
    die "BACKUP_BEFORE_DEPLOY=true nhưng không thấy backup.sh trong $DEPLOY_DIR"
  fi
fi

export IMAGE_TAG
if [ "${SKIP_PULL:-false}" = true ]; then
  log "Bỏ qua bước kéo image (SKIP_PULL=true): dùng image đã có trên máy"
else
  log "Kéo image"
  compose pull --quiet
fi
log "Cập nhật container"
# "up -d" tự thất bại khi một dịch vụ phụ thuộc báo không khỏe: phải bắt lỗi này để còn quay lui
UP_OK=true
compose up -d --remove-orphans || UP_OK=false

if [ "$UP_OK" = true ] && wait_healthy; then
  log "Tất cả container đã khỏe"
  show_status
  printf '%s' "$IMAGE_TAG" >"$TAG_FILE"
  printf '%s %s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$IMAGE_TAG" >>"$HISTORY_FILE"
  tail -n 20 "$HISTORY_FILE" >"$HISTORY_FILE.tmp" && mv "$HISTORY_FILE.tmp" "$HISTORY_FILE"
  docker image prune -f >/dev/null 2>&1 || true
  log "Hoàn tất: $IMAGE_TAG"
  exit 0
fi

log "Cập nhật KHÔNG đạt (không khỏe trong ${HEALTH_TIMEOUT}s hoặc container không khởi động được)"
show_status
show_failing_logs

if [ -n "$PREVIOUS_TAG" ] && [ "$PREVIOUS_TAG" != "$IMAGE_TAG" ]; then
  log "Quay về bản trước: $PREVIOUS_TAG"
  export IMAGE_TAG="$PREVIOUS_TAG"
  UP_OK=true
  compose up -d --remove-orphans || UP_OK=false
  if [ "$UP_OK" = true ] && wait_healthy; then
    log "Đã quay về $PREVIOUS_TAG và hệ thống khỏe lại"
  else
    log "Quay lui xong nhưng hệ thống vẫn chưa khỏe, cần xử lý thủ công"
    show_status
  fi
else
  log "Không có bản trước để quay về"
fi
exit 1
