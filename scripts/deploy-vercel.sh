#!/usr/bin/env bash
# ==============================================================================
# MEGO: đặt GIAO DIỆN (frontend) lên Vercel, còn backend vẫn chạy trên máy bạn và được mở ra internet bằng một tunnel.
# Vercel chuyển mọi yêu cầu /api và /uploads về tunnel (rewrite phía máy chủ Vercel), nên trình duyệt chỉ nói chuyện với
# một địa chỉ Vercel: không phải sửa mã giao diện.
#
#   bash scripts/deploy-vercel.sh <địa-chỉ-tunnel-https> [tên-dự-án=mego-test] [--update-cors]
#
# Điều kiện:
#   - đã chạy `vercel login` (tài khoản Vercel của bạn);
#   - backend đang chạy (docker compose, gateway ở cổng 8080) và tunnel đang mở (scripts/start-tunnel.sh);
#   - --update-cors: thêm địa chỉ Vercel vào APP_CORS_ALLOWED_ORIGINS trong .env gốc rồi khởi động lại gateway và core.
#     Backend chỉ chấp nhận yêu cầu POST từ các origin có trong danh sách này, nên bước này BẮT BUỘC (làm tay nếu không dùng cờ).
# Mỗi khi tunnel đổi link, chạy lại script này (khoảng 1 phút) để Vercel trỏ về link mới.
# Biến: MEGO_COMPOSE_PROJECT (mặc định mego-verify) là tên project compose của stack đang chạy, dùng cho --update-cors.
# ==============================================================================
set -Eeuo pipefail

die() { printf '[vercel] LỖI: %s\n' "$*" >&2; exit 1; }
log() { printf '[vercel] %s\n' "$*"; }

TUNNEL=""
PROJECT="mego-test"
UPDATE_CORS=false
positional=0
for arg in "$@"; do
  case "$arg" in
    --update-cors) UPDATE_CORS=true ;;
    *)
      positional=$((positional + 1))
      if [ "$positional" -eq 1 ]; then TUNNEL="$arg"; elif [ "$positional" -eq 2 ]; then PROJECT="$arg"; fi
      ;;
  esac
done

REPO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
COMPOSE_PROJECT="${MEGO_COMPOSE_PROJECT:-mego-verify}"

TUNNEL="${TUNNEL%/}"
[[ "$TUNNEL" =~ ^https://[A-Za-z0-9.-]+$ ]] || die "Cách dùng: bash scripts/deploy-vercel.sh https://<tunnel> [tên-dự-án] [--update-cors]"
[[ "$PROJECT" =~ ^[a-z0-9][a-z0-9-]{1,50}$ ]] || die "Tên dự án chỉ gồm chữ thường, số và dấu gạch ngang"
command -v vercel >/dev/null 2>&1 || die "Chưa cài Vercel CLI (npm i -g vercel)"
vercel whoami >/dev/null 2>&1 || die "Chưa đăng nhập Vercel. Chạy: vercel login"

log "Kiểm tra tunnel $TUNNEL"
curl -fsS --max-time 20 -o /dev/null "$TUNNEL/api/destinations" \
  || die "Tunnel không trả lời $TUNNEL/api/destinations. Backend đã chạy và tunnel còn mở chưa?"

# Cấu hình Vercel: /api và /uploads đi về tunnel, còn lại là trang web một trang (SPA).
# Tệp tĩnh trong dist được Vercel phục vụ trước các rewrite nên dòng cuối chỉ bắt các đường dẫn của giao diện.
log "Sinh frontend/vercel.json (trỏ về $TUNNEL)"
cat > "$REPO_DIR/frontend/vercel.json" <<EOF
{
  "rewrites": [
    { "source": "/api/:path*", "destination": "$TUNNEL/api/:path*" },
    { "source": "/uploads/:path*", "destination": "$TUNNEL/uploads/:path*" },
    { "source": "/(.*)", "destination": "/index.html" }
  ]
}
EOF

cd "$REPO_DIR/frontend"
log "Liên kết dự án Vercel '$PROJECT' (tạo mới nếu chưa có)"
vercel link --yes --project "$PROJECT" >/dev/null

log "Dựng và triển khai lên Vercel (mất khoảng 1 đến 2 phút)"
OUT="$(mktemp)"
# Git Bash trên Windows tự đổi đối số dạng "KEY=/api" thành "KEY=C:/Program Files/Git/api" khi gọi chương trình Windows,
# làm giao diện gọi sai địa chỉ ("Unsupported protocol C:" / "Không thể kết nối tới máy chủ"). Tắt việc đổi đường dẫn này.
MSYS_NO_PATHCONV=1 MSYS2_ARG_CONV_EXCL='*' vercel deploy --prod --yes \
  --build-env VITE_API_BASE_URL=/api \
  --build-env VITE_PARTNER_USE_MOCK=false >"$OUT" 2>&1 || { tail -n 25 "$OUT" >&2; die "Triển khai Vercel thất bại"; }

mapfile -t URLS < <(grep -aoE 'https://[A-Za-z0-9.-]+\.vercel\.app' "$OUT" | sort -u)
[ "${#URLS[@]}" -gt 0 ] || { tail -n 25 "$OUT" >&2; die "Không đọc được địa chỉ từ kết quả Vercel"; }
ALIAS=""
for u in "${URLS[@]}"; do
  if [ "$u" = "https://$PROJECT.vercel.app" ]; then ALIAS="$u"; fi
done
[ -n "$ALIAS" ] || ALIAS="${URLS[0]}"
log "Địa chỉ Vercel: ${URLS[*]}"

if [ "$UPDATE_CORS" = true ]; then
  ENV_FILE="$REPO_DIR/.env"
  [ -f "$ENV_FILE" ] || die "Không thấy $ENV_FILE để cập nhật CORS"
  cur="$(grep -E '^APP_CORS_ALLOWED_ORIGINS=' "$ENV_FILE" | tail -n1 | cut -d= -f2- | tr -d '\r')"
  new="$cur"
  for u in "${URLS[@]}"; do
    case ",$new," in *",$u,"*) ;; *) new="${new:+$new,}$u" ;; esac
  done
  if [ "$new" != "$cur" ]; then
    log "Thêm địa chỉ Vercel vào APP_CORS_ALLOWED_ORIGINS trong .env"
    if grep -qE '^APP_CORS_ALLOWED_ORIGINS=' "$ENV_FILE"; then
      sed -i "s|^APP_CORS_ALLOWED_ORIGINS=.*|APP_CORS_ALLOWED_ORIGINS=$new|" "$ENV_FILE"
    else
      printf '\nAPP_CORS_ALLOWED_ORIGINS=%s\n' "$new" >> "$ENV_FILE"
    fi
    log "Khởi động lại api-gateway và core-business-service để nhận CORS mới"
    (cd "$REPO_DIR" && docker compose -p "$COMPOSE_PROJECT" -f infrastructure/docker-compose.yml up -d api-gateway core-business-service)
    for _ in $(seq 1 40); do
      if curl -fsS --max-time 5 -o /dev/null "$TUNNEL/api/destinations" 2>/dev/null; then break; fi
      sleep 3
    done
  else
    log "CORS đã có địa chỉ Vercel"
  fi
else
  printf '\n[vercel] CHÚ Ý: chưa dùng --update-cors. Hãy thêm %s vào APP_CORS_ALLOWED_ORIGINS (gateway và core), nếu không đăng nhập và các thao tác ghi sẽ bị chặn.\n' "$ALIAS"
fi

log "Kiểm tra qua địa chỉ Vercel"
curl -fsS --max-time 30 --retry 5 --retry-delay 3 --retry-all-errors -o /dev/null "$ALIAS/" || die "Trang chủ trên Vercel chưa trả lời"

# Giao diện phải gọi API bằng đường dẫn tương đối /api. Đọc các file JS đã dựng để bắt các địa chỉ sai
# (đường dẫn Windows bị chèn vào, hoặc localhost của máy dev) trước khi báo thành công.
log "Kiểm tra địa chỉ API trong mã giao diện đã dựng"
BAD=""
main_js="$(curl -fsS --max-time 30 "$ALIAS/" | grep -oE '/assets/[A-Za-z0-9_-]+\.js' | head -n1 || true)"
[ -n "$main_js" ] || die "Không tìm thấy file JS chính của giao diện"
chunks="$( { printf '%s\n' "$main_js"; curl -fsS --max-time 30 "$ALIAS$main_js" | grep -oE 'assets/[A-Za-z0-9_-]+\.js' | sed 's#^#/#'; } | sort -u)"
while IFS= read -r js; do
  [ -n "$js" ] || continue
  body="$(curl -fsS --max-time 30 "$ALIAS$js" || true)"
  if printf '%s' "$body" | grep -qE 'Program Files|[A-Z]:/[A-Za-z]|localhost:8080/api'; then BAD="$BAD $js"; fi
done <<< "$chunks"
[ -z "$BAD" ] || die "Giao diện đã dựng chứa địa chỉ API sai (đường dẫn Windows hoặc localhost) trong:$BAD"
curl -fsS --max-time 30 --retry 5 --retry-delay 3 --retry-all-errors -o /dev/null "$ALIAS/api/destinations" \
  || die "Vercel chưa chuyển được /api tới tunnel (kiểm tra tunnel còn mở)"
code="$(curl -s -o /dev/null -w '%{http_code}' --max-time 30 -X POST "$ALIAS/api/auth/login" \
  -H "Origin: $ALIAS" -H 'Content-Type: application/json' -d '{"email":"x@x.x","password":"x"}')"
case "$code" in
  400 | 401) log "Đăng nhập qua Vercel đến được backend (mã $code với tài khoản giả là đúng)" ;;
  403) die "Backend chặn Origin $ALIAS (403): hãy thêm nó vào APP_CORS_ALLOWED_ORIGINS rồi khởi động lại gateway và core" ;;
  *) log "CHÚ Ý: đăng nhập thử trả mã $code" ;;
esac

printf '\n==============================================================================\n'
printf ' ĐÃ LÊN LINK: %s\n' "$ALIAS"
printf '==============================================================================\n'
printf ' Link chỉ hoạt động khi máy bạn bật, stack đang chạy và tunnel còn mở.\n'
printf ' Tunnel đổi link thì chạy lại: bash scripts/deploy-vercel.sh <link-mới> %s --update-cors\n\n' "$PROJECT"
