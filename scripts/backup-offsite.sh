#!/usr/bin/env bash
# ==============================================================================
# MEGO: chép một bản sao lưu RA NGOÀI máy chủ (sao lưu cùng máy không cứu được khi mất cả máy).
# Thường do backup.sh tự gọi sau mỗi lần sao lưu; chạy tay được:
#   DEPLOY_ENV=production bash backup-offsite.sh backups/20261126-030000
#
# Chọn MỘT cách đích, đặt trong .env của môi trường (hoặc biến môi trường):
#   OFFSITE_RCLONE_REMOTE   vd mykho:mego/production   (rclone: S3, Google Drive, SFTP, Backblaze...). Khuyến nghị.
#                           Dữ liệu có thông tin cá nhân của khách: dùng remote mã hóa (rclone crypt) hoặc kho đã bật mã hóa.
#   OFFSITE_RSYNC_TARGET    vd backup@host-khac:/srv/mego/production   (rsync qua SSH)
#     OFFSITE_SSH_KEY       khóa SSH riêng dành cho việc này (tùy chọn)
#   OFFSITE_DIR             thư mục đích cục bộ, vd ổ đĩa gắn ngoài hoặc ổ mạng đã mount: /mnt/backup/mego
# Tùy chọn: OFFSITE_KEEP_DAYS (mặc định 30) số ngày giữ ở đích (rclone và OFFSITE_DIR tự dọn; rsync thì phía đích tự dọn).
#
# Mã thoát: 0 = đã chép và kiểm tra; 10 = chưa cấu hình đích nào; khác = lỗi.
# Khi thành công ghi .offsite_last_ok (giờ UNIX và tên bản) để monitor.sh cảnh báo nếu lâu không chép được.
# ==============================================================================
set -Eeuo pipefail

log() { printf '[offsite %s] %s\n' "$(date '+%H:%M:%S')" "$*"; }
die() { log "LỖI: $*" >&2; exit 1; }

: "${DEPLOY_ENV:?Thiếu DEPLOY_ENV (staging hoặc production)}"
SRC="${1:-}"
[ -n "$SRC" ] && [ -d "$SRC" ] || die "Cách dùng: DEPLOY_ENV=<env> bash backup-offsite.sh <thư-mục-sao-lưu>"
SRC="${SRC%/}"
NAME="$(basename "$SRC")"

DEPLOY_DIR="${DEPLOY_DIR:-$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)}"
cd "$DEPLOY_DIR"

# Đọc một khóa từ .env mà không "source" cả file (giá trị có thể chứa ký tự đặc biệt)
dotenv_get() {
  [ -f .env ] || return 0
  grep -E "^$1=" .env | tail -n1 | cut -d= -f2- || true
}
RCLONE_REMOTE="${OFFSITE_RCLONE_REMOTE:-$(dotenv_get OFFSITE_RCLONE_REMOTE)}"
RSYNC_TARGET="${OFFSITE_RSYNC_TARGET:-$(dotenv_get OFFSITE_RSYNC_TARGET)}"
SSH_KEY="${OFFSITE_SSH_KEY:-$(dotenv_get OFFSITE_SSH_KEY)}"
DIR_TARGET="${OFFSITE_DIR:-$(dotenv_get OFFSITE_DIR)}"
KEEP_DAYS="${OFFSITE_KEEP_DAYS:-$(dotenv_get OFFSITE_KEEP_DAYS)}"
KEEP_DAYS="${KEEP_DAYS:-30}"

configured=0
[ -n "$RCLONE_REMOTE" ] && configured=$((configured + 1))
[ -n "$RSYNC_TARGET" ] && configured=$((configured + 1))
[ -n "$DIR_TARGET" ] && configured=$((configured + 1))
if [ "$configured" -eq 0 ]; then
  log "Chưa cấu hình đích sao lưu ra ngoài (OFFSITE_RCLONE_REMOTE, OFFSITE_RSYNC_TARGET hoặc OFFSITE_DIR)"
  exit 10
fi
[ "$configured" -eq 1 ] || die "Chỉ đặt MỘT trong OFFSITE_RCLONE_REMOTE, OFFSITE_RSYNC_TARGET, OFFSITE_DIR"

[ -f "$SRC/SHA256SUMS" ] || die "Bản sao lưu thiếu SHA256SUMS"
log "Kiểm tra bản gốc trước khi chép"
(cd "$SRC" && sha256sum -c --quiet SHA256SUMS) || die "Bản sao lưu gốc đã hỏng, không chép ra ngoài"

if [ -n "$RCLONE_REMOTE" ]; then
  command -v rclone >/dev/null 2>&1 || die "Không thấy rclone (cài rclone hoặc dùng cách đích khác)"
  log "rclone -> $RCLONE_REMOTE/$NAME"
  rclone copy "$SRC" "$RCLONE_REMOTE/$NAME" --checksum
  rclone check "$SRC" "$RCLONE_REMOTE/$NAME" --one-way
  rclone delete "$RCLONE_REMOTE" --min-age "${KEEP_DAYS}d" --rmdirs || log "Không dọn được bản cũ ở đích (bỏ qua)"
elif [ -n "$RSYNC_TARGET" ]; then
  command -v rsync >/dev/null 2>&1 || die "Không thấy rsync"
  ssh_cmd="ssh -o BatchMode=yes -o StrictHostKeyChecking=yes"
  if [ -n "$SSH_KEY" ]; then ssh_cmd="$ssh_cmd -i $SSH_KEY"; fi
  log "rsync -> $RSYNC_TARGET/$NAME"
  rsync -a --checksum -e "$ssh_cmd" "$SRC" "$RSYNC_TARGET/"
else
  DEST="$DIR_TARGET/$DEPLOY_ENV"
  mkdir -p "$DEST"
  log "Chép vào $DEST/$NAME"
  rm -rf "$DEST/$NAME.partial"
  cp -a "$SRC" "$DEST/$NAME.partial"
  (cd "$DEST/$NAME.partial" && sha256sum -c --quiet SHA256SUMS) || { rm -rf "$DEST/$NAME.partial"; die "Bản chép bị sai checksum"; }
  rm -rf "${DEST:?}/${NAME:?}"
  mv "$DEST/$NAME.partial" "$DEST/$NAME"
  find "$DEST" -mindepth 1 -maxdepth 1 -type d -name '20[0-9][0-9][0-9][0-9][0-9][0-9]-[0-9][0-9][0-9][0-9][0-9][0-9]' \
    -mtime +"$KEEP_DAYS" -exec rm -rf {} + 2>/dev/null || true
fi

printf '%s %s\n' "$(date +%s)" "$NAME" > .offsite_last_ok
log "Đã chép ra ngoài và kiểm tra: $NAME"
