#!/usr/bin/env bash
# ==============================================================================
# MEGO: khôi phục một môi trường từ bản sao lưu do backup.sh tạo ra.
# CẢNH BÁO: GHI ĐÈ toàn bộ dữ liệu hiện tại của môi trường (MariaDB, PostgreSQL, MongoDB, uploads).
#
#   DEPLOY_ENV=staging bash restore.sh /opt/mego/staging/backups/20261126-030000 --yes
#
# Việc script làm:
#   1. Kiểm tra SHA256SUMS của bản sao lưu.
#   2. Khôi phục uploads (khi core còn chạy).
#   3. Dừng core, ai, tracking, gateway để không ghi dữ liệu trong lúc khôi phục.
#   4. Khôi phục MariaDB, PostgreSQL, MongoDB.
#   5. Khởi động lại các dịch vụ vừa dừng.
# Không có cờ --yes thì chỉ in cảnh báo và thoát, không đổi gì.
# Nên sao lưu trạng thái hiện tại trước (bash backup.sh) nếu chưa chắc.
# ==============================================================================
set -Eeuo pipefail

log() { printf '[restore %s] %s\n' "$(date '+%H:%M:%S')" "$*"; }
die() { log "LỖI: $*" >&2; exit 1; }

: "${DEPLOY_ENV:?Thiếu DEPLOY_ENV (staging hoặc production)}"
case "$DEPLOY_ENV" in
  staging | production) ;;
  *) die "DEPLOY_ENV phải là staging hoặc production, nhận được: $DEPLOY_ENV" ;;
esac

SRC="${1:-}"
CONFIRM="${2:-}"
[ -n "$SRC" ] && [ -d "$SRC" ] || die "Cách dùng: DEPLOY_ENV=<env> bash restore.sh <thư-mục-sao-lưu> --yes"

PROJECT="${COMPOSE_PROJECT:-mego-${DEPLOY_ENV}}"
cid() {
  docker ps -q --filter "label=com.docker.compose.project=$PROJECT" --filter "label=com.docker.compose.service=$1" | head -n1
}

if [ "$CONFIRM" != "--yes" ]; then
  log "Sẽ GHI ĐÈ toàn bộ dữ liệu của $PROJECT bằng bản sao lưu $SRC."
  log "Chạy lại với --yes để xác nhận."
  exit 2
fi

for f in mariadb.sql.gz postgres.sql.gz mongo.archive.gz uploads.tar.gz SHA256SUMS; do
  [ -f "$SRC/$f" ] || die "Bản sao lưu thiếu file $f"
done
log "Kiểm tra SHA256SUMS"
(cd "$SRC" && sha256sum -c --quiet SHA256SUMS) || die "Bản sao lưu bị hỏng hoặc bị sửa, dừng khôi phục"

DB="$(cid mariadb)"; PG="$(cid postgres-ai)"; MONGO="$(cid mongodb)"; CORE="$(cid core-business-service)"
for pair in "mariadb:$DB" "postgres-ai:$PG" "mongodb:$MONGO" "core-business-service:$CORE"; do
  [ -n "${pair#*:}" ] || die "Không thấy container ${pair%%:*} đang chạy của $PROJECT"
done
AI="$(cid ai-service)"; TRACKING="$(cid tracking-service)"; GATEWAY="$(cid api-gateway)"

log "Khôi phục uploads"
gzip -dc "$SRC/uploads.tar.gz" | docker exec -i "$CORE" sh -c 'rm -rf /app/uploads/* 2>/dev/null; exec tar xf - -C /app'

log "Dừng các dịch vụ ứng dụng"
STOPPED=()
for c in "$GATEWAY" "$AI" "$TRACKING" "$CORE"; do
  if [ -n "$c" ]; then docker stop "$c" >/dev/null; STOPPED+=("$c"); fi
done

log "MariaDB"
gzip -dc "$SRC/mariadb.sql.gz" | docker exec -i "$DB" sh -c 'exec mariadb -uroot -p"$MARIADB_ROOT_PASSWORD"'

log "PostgreSQL"
gzip -dc "$SRC/postgres.sql.gz" | docker exec -i "$PG" sh -c 'exec psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1 -q -o /dev/null'

log "MongoDB"
docker exec -i "$MONGO" mongorestore --archive --gzip --drop --quiet < "$SRC/mongo.archive.gz"

log "Khởi động lại: core trước, rồi các dịch vụ còn lại"
docker start "$CORE" >/dev/null
for c in "$AI" "$TRACKING" "$GATEWAY"; do
  if [ -n "$c" ]; then docker start "$c" >/dev/null; fi
done
log "Hoàn tất. Kiểm tra: docker compose -p $PROJECT ps (chờ các container báo khỏe)"
