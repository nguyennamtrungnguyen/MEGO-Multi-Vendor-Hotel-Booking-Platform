#!/usr/bin/env bash
# ==============================================================================
# MEGO: đẩy mã nguồn đang có trên máy bạn lên máy chủ qua SSH rồi chạy quickstart ở đó.
# Dùng khi máy chủ không clone được repo (repo riêng tư, hoặc muốn đưa lên cả thay đổi CHƯA commit).
#
#   bash scripts/push-to-server.sh ubuntu@<IP> [install|update|status] [tùy chọn quickstart dạng KEY=VAL ...]
#   vd: bash scripts/push-to-server.sh ubuntu@203.0.113.5 install
#       bash scripts/push-to-server.sh ubuntu@203.0.113.5 update
#       bash scripts/push-to-server.sh ubuntu@203.0.113.5 install MEGO_DOMAIN=mego.example.com
#
# Việc làm: kiểm tra SSH (dùng khóa SSH sẵn có trên máy bạn, không hỏi mật khẩu), đóng gói các file của repo
# (file git theo dõi + file mới chưa bị .gitignore; KHÔNG gồm .env, node_modules, target, dist), giải nén vào ~/mego trên
# máy chủ, rồi chạy: sudo bash scripts/quickstart.sh <lệnh>.
# Biến: SSH_OPTS (thêm tùy chọn cho ssh, vd "-i ~/.ssh/oracle_key -p 22").
# ==============================================================================
set -Eeuo pipefail

die() { printf '[push] LỖI: %s\n' "$*" >&2; exit 1; }
log() { printf '[push] %s\n' "$*"; }

TARGET="${1:-}"
CMD="${2:-install}"
shift 2 2>/dev/null || true
[[ "$TARGET" =~ ^[A-Za-z0-9._-]+@[A-Za-z0-9.:-]+$ ]] || die "Cách dùng: bash scripts/push-to-server.sh user@máy-chủ [install|update|status] [KEY=VAL ...]"
case "$CMD" in install | update | status) ;; *) die "Lệnh phải là install, update hoặc status" ;; esac

EXTRA_ENV=""
for kv in "$@"; do
  [[ "$kv" =~ ^[A-Z_][A-Z0-9_]*=[^\'[:space:]]*$ ]] || die "Tùy chọn không hợp lệ (cần KEY=VAL, không khoảng trắng hay dấu nháy): $kv"
  EXTRA_ENV="$EXTRA_ENV $kv"
done

REPO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
# shellcheck disable=SC2086
SSH=(ssh -o BatchMode=yes -o ServerAliveInterval=30 -o StrictHostKeyChecking=accept-new ${SSH_OPTS:-})

log "Kiểm tra SSH tới $TARGET"
"${SSH[@]}" "$TARGET" 'echo ok' >/dev/null 2>&1 \
  || die "Không SSH được vào $TARGET bằng khóa sẵn có. Thử tay: ssh $TARGET (đúng IP, đúng user, khóa đã thêm lúc tạo máy?)"

if [ "$CMD" != status ]; then
  cd "$REPO_DIR"
  # Không bao giờ gửi .env của máy bạn (có bí mật thật). Máy chủ có .env riêng do quickstart tạo.
  # Lọc tường minh vì .env có thể vẫn đang được git theo dõi (chưa chạy git rm --cached .env).
  SECRET_FILES='^(\.env|infrastructure/\.env|\.env\.local)$'
  count="$(git ls-files -co --exclude-standard | grep -cvE "$SECRET_FILES" || true)"
  log "Đóng gói $count file (gồm cả thay đổi chưa commit, không gồm .env) và gửi lên ~/mego"
  git ls-files -z -co --exclude-standard \
    | grep -zvE "$SECRET_FILES" \
    | tar --null -czf - -T - \
    | "${SSH[@]}" "$TARGET" 'set -e; rm -rf ~/mego.new; mkdir -p ~/mego.new; tar -xzf - -C ~/mego.new; \
        find ~/mego.new/scripts -name "*.sh" -exec sed -i "s/\r$//" {} +; \
        rm -rf ~/mego; mv ~/mego.new ~/mego; echo "đã giải nén $(find ~/mego -type f | wc -l) file"'
fi

log "Chạy quickstart $CMD trên máy chủ (lần đầu mất 10 đến 20 phút để cài Docker và dựng image)"
"${SSH[@]}" "$TARGET" "cd ~/mego && sudo env QUICKSTART_SKIP_GIT=true$EXTRA_ENV bash scripts/quickstart.sh $CMD"
