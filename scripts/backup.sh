#!/usr/bin/env bash
# ==============================================================================
# MEGO: sao lưu một môi trường (staging hoặc production) đang chạy.
# Chạy TRÊN MÁY CHỦ, trong thư mục môi trường (vd /opt/mego/production). Gọi tay, từ cron,
# hoặc tự động trước mỗi lần deploy (deploy.sh với BACKUP_BEFORE_DEPLOY=true).
#
# Sao lưu:
#   mariadb.sql.gz        MariaDB (dữ liệu nghiệp vụ của core)
#   postgres.sql.gz       PostgreSQL (vector và lịch sử chatbot của ai-service)
#   mongo.archive.gz      MongoDB (sự kiện hành vi của tracking-service)
#   uploads.tar.gz        file khách tải lên (ảnh, giấy tờ)
#   SHA256SUMS            để kiểm tra file không hỏng trước khi khôi phục
# Mỗi lần ghi vào thư mục mới <BACKUP_ROOT>/<ngày-giờ>; thư mục chỉ xuất hiện khi mọi phần đã xong và kiểm tra đạt.
# Mật khẩu không xuất hiện trên dòng lệnh: lệnh dump chạy trong container và đọc biến môi trường của chính container.
#
# Biến môi trường:
#   DEPLOY_ENV        (bắt buộc) staging | production
#   BACKUP_ROOT       thư mục chứa các bản sao lưu, mặc định <thư-mục-môi-trường>/backups
#   BACKUP_KEEP_DAYS  giữ bao nhiêu ngày, mặc định 14
#   MIN_FREE_MB       từ chối sao lưu nếu ổ đĩa còn ít hơn số MB này, mặc định 1024
# Sau khi xong, nếu đã cấu hình OFFSITE_* thì tự chép ra ngoài máy chủ bằng backup-offsite.sh (OFFSITE_DISABLED=true để tắt).
# Sao lưu chỉ nằm cùng máy chủ không cứu được khi mất cả máy: hãy cấu hình OFFSITE_* (xem .github/DEPLOY.md).
# ==============================================================================
set -Eeuo pipefail

log() { printf '[backup %s] %s\n' "$(date '+%H:%M:%S')" "$*"; }
die() { log "LỖI: $*" >&2; exit 1; }

: "${DEPLOY_ENV:?Thiếu DEPLOY_ENV (staging hoặc production)}"
case "$DEPLOY_ENV" in
  staging | production) ;;
  *) die "DEPLOY_ENV phải là staging hoặc production, nhận được: $DEPLOY_ENV" ;;
esac

DEPLOY_DIR="${DEPLOY_DIR:-$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)}"
PROJECT="${COMPOSE_PROJECT:-mego-${DEPLOY_ENV}}"
BACKUP_ROOT="${BACKUP_ROOT:-$DEPLOY_DIR/backups}"
KEEP_DAYS="${BACKUP_KEEP_DAYS:-14}"
MIN_FREE_MB="${MIN_FREE_MB:-1024}"

cd "$DEPLOY_DIR"
mkdir -p "$BACKUP_ROOT"

# Tìm container theo nhãn compose, không cần biến IMAGE_PREFIX/IMAGE_TAG
cid() {
  docker ps -q --filter "label=com.docker.compose.project=$PROJECT" --filter "label=com.docker.compose.service=$1" | head -n1
}

DB="$(cid mariadb)"; PG="$(cid postgres-ai)"; MONGO="$(cid mongodb)"; CORE="$(cid core-business-service)"
for pair in "mariadb:$DB" "postgres-ai:$PG" "mongodb:$MONGO" "core-business-service:$CORE"; do
  [ -n "${pair#*:}" ] || die "Không thấy container ${pair%%:*} đang chạy của $PROJECT"
done

free_mb="$(df -Pm "$BACKUP_ROOT" | awk 'NR==2 {print $4}')"
[ "${free_mb:-0}" -ge "$MIN_FREE_MB" ] || die "Ổ đĩa chỉ còn ${free_mb} MB, cần tối thiểu ${MIN_FREE_MB} MB"

STAMP="$(date '+%Y%m%d-%H%M%S')"
TMP="$BACKUP_ROOT/.partial-$STAMP"
FINAL="$BACKUP_ROOT/$STAMP"
trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP"

log "MariaDB"
docker exec -i "$DB" sh -c 'exec mariadb-dump -uroot -p"$MARIADB_ROOT_PASSWORD" --single-transaction --routines --triggers --events --add-drop-database --databases "$MARIADB_DATABASE"' \
  | gzip > "$TMP/mariadb.sql.gz"

log "PostgreSQL"
docker exec -i "$PG" sh -c 'exec pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists' \
  | gzip > "$TMP/postgres.sql.gz"

log "MongoDB"
docker exec -i "$MONGO" mongodump --archive --gzip --quiet > "$TMP/mongo.archive.gz"

log "Thư mục uploads"
docker exec -i "$CORE" sh -c 'mkdir -p /app/uploads && exec tar czf - -C /app uploads' > "$TMP/uploads.tar.gz"

log "Kiểm tra các file vừa tạo"
for f in mariadb.sql.gz postgres.sql.gz mongo.archive.gz uploads.tar.gz; do
  [ -s "$TMP/$f" ] || die "File $f rỗng"
  gzip -t "$TMP/$f" || die "File $f không phải gzip hợp lệ"
done
# Một bản dump MariaDB hợp lệ luôn kết thúc bằng dòng ghi nhận hoàn tất
gzip -dc "$TMP/mariadb.sql.gz" | tail -n 3 | grep -q "Dump completed" || die "Bản dump MariaDB không đầy đủ"
(cd "$TMP" && sha256sum mariadb.sql.gz postgres.sql.gz mongo.archive.gz uploads.tar.gz > SHA256SUMS)

mv "$TMP" "$FINAL"
trap - EXIT
log "Xong: $FINAL ($(du -sh "$FINAL" | cut -f1))"

# Xóa bản cũ (chỉ thư mục có tên dạng ngày-giờ, không đụng tới thứ khác)
find "$BACKUP_ROOT" -mindepth 1 -maxdepth 1 -type d -name '20[0-9][0-9][0-9][0-9][0-9][0-9]-[0-9][0-9][0-9][0-9][0-9][0-9]' \
  -mtime +"$KEEP_DAYS" -exec rm -rf {} + 2>/dev/null || true
log "Đã dọn các bản cũ hơn ${KEEP_DAYS} ngày"

# Chép ra ngoài máy chủ nếu đã cấu hình (OFFSITE_*). Chép lỗi KHÔNG làm hỏng lần sao lưu này (bản trên máy vẫn còn);
# monitor.sh sẽ cảnh báo nếu lâu không chép được.
if [ "${OFFSITE_DISABLED:-false}" != true ] && [ -f "$DEPLOY_DIR/backup-offsite.sh" ]; then
  offsite_rc=0
  offsite_script="$DEPLOY_DIR/backup-offsite.sh"
  DEPLOY_ENV="$DEPLOY_ENV" DEPLOY_DIR="$DEPLOY_DIR" bash "$offsite_script" "$FINAL" || offsite_rc=$?
  case "$offsite_rc" in
    0) ;;
    10) log "Chưa cấu hình sao lưu ra ngoài (OFFSITE_*): bản sao lưu chỉ nằm trên máy chủ này" ;;
    *) log "CẢNH BÁO: chép ra ngoài thất bại (mã $offsite_rc). Bản trên máy chủ vẫn còn." ;;
  esac
fi
