#!/usr/bin/env node
// ==============================================================================
// MEGO: kiểm tải nhẹ để biết hệ thống chịu được bao nhiêu người dùng cùng lúc.
// Mỗi "người dùng ảo" lặp lại hành vi của một khách: mở trang chủ, xem điểm đến, danh sách khách sạn, tiện ích,
// (tùy chọn) đăng nhập rồi xem thông tin tài khoản; nghỉ ngẫu nhiên giữa các thao tác như người thật.
//
//   node scripts/loadtest.mjs --url https://mego.example.com --users 10 --duration 60
//   node scripts/loadtest.mjs --url http://127.0.0.1:5174 --users 50 --duration 120 --login customer@mego.vn:Customer@123
//
// Tham số:
//   --url         địa chỉ gốc (bắt buộc)
//   --users       số người dùng ảo chạy song song (mặc định 10)
//   --duration    số giây chạy (mặc định 60)
//   --think       thời gian nghỉ trung bình giữa hai thao tác, mili giây (mặc định 800)
//   --login       email:mật-khẩu của một tài khoản khách để thử cả luồng cần đăng nhập
//   --book        hotelId:roomTypeId (số) để mọi người dùng ảo CÙNG LÚC đặt cùng hạng phòng, cùng ngày (cần --login): kiểm tra va chạm
//                 khi nhiều người đặt một phòng. Đơn bị từ chối vì trùng hoặc hết phòng (HTTP 400/409) là bình thường; chỉ lỗi 5xx là lỗi
//   --max-p95     ngưỡng p95 (ms) để coi là đạt (mặc định 1500)
//   --max-errors  tỷ lệ lỗi tối đa % để coi là đạt (mặc định 1)
// Mã thoát: 0 = đạt cả hai ngưỡng, 1 = vượt ngưỡng, 2 = sai tham số hoặc không kết nối được.
// Cần Node 18 trở lên. Chỉ chạy vào hệ thống của bạn; không dùng để tấn công hệ thống người khác.
// ==============================================================================

const args = process.argv.slice(2);
const opt = (name, fallback) => {
  const i = args.indexOf(`--${name}`);
  return i >= 0 && args[i + 1] !== undefined ? args[i + 1] : fallback;
};

const baseUrl = (opt("url", "") || "").replace(/\/+$/, "");
const users = Number(opt("users", 10));
const durationSec = Number(opt("duration", 60));
const thinkMs = Number(opt("think", 800));
const login = opt("login", "");
const book = opt("book", "");
const maxP95 = Number(opt("max-p95", 1500));
const maxErrorPct = Number(opt("max-errors", 1));

if (!/^https?:\/\//.test(baseUrl) || !(users >= 1) || !(durationSec >= 1)) {
  console.error("Cách dùng: node scripts/loadtest.mjs --url https://ten-mien --users 10 --duration 60 [--login email:matkhau]");
  process.exit(2);
}

/** @type {Record<string, {ms: number[], errors: number}>} */
const stats = {};
const record = (name, ms, ok) => {
  const s = (stats[name] ??= { ms: [], errors: 0 });
  s.ms.push(ms);
  if (!ok) s.errors += 1;
};

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));
const think = () => sleep(thinkMs * (0.5 + Math.random()));

async function hit(name, path, init = {}) {
  const started = performance.now();
  let ok = false;
  let body = null;
  try {
    const res = await fetch(baseUrl + path, { ...init, signal: AbortSignal.timeout(20000) });
    ok = init.acceptStatus ? init.acceptStatus(res.status) : res.status >= 200 && res.status < 400;
    if (ok && init.wantJson) body = await res.json().catch(() => null);
    else await res.arrayBuffer().catch(() => null);
  } catch {
    ok = false;
  }
  record(name, performance.now() - started, ok);
  return { ok, body };
}

async function authenticate() {
  if (!login) return null;
  const [email, ...rest] = login.split(":");
  const password = rest.join(":");
  const { ok, body } = await hit("đăng nhập", "/api/auth/login", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email, password }),
    wantJson: true,
  });
  const token = ok && body ? body.jwt ?? body.token ?? body.accessToken : null;
  if (!token && login) console.error(`Đăng nhập ${email} không lấy được token: các thao tác cần đăng nhập sẽ bị bỏ qua.`);
  return token ? { Authorization: `Bearer ${token}` } : null;
}

const deadline = Date.now() + durationSec * 1000;

async function virtualUser(index) {
  // Có --book thì không rải thời điểm bắt đầu: cả đàn đặt phòng cùng lúc để thử va chạm
  if (!book) await sleep(Math.random() * Math.min(2000, thinkMs * 2)); // không dồn cả đàn vào cùng một mili giây
  const auth = await authenticate();
  if (book && auth) {
    const [hotelId, roomTypeId] = book.split(":").map(Number);
    const day = (n) => new Date(Date.now() + n * 86400000).toISOString().slice(0, 10);
    await hit("đặt phòng đồng thời", "/api/customer/bookings/bank-transfer", {
      method: "POST",
      headers: { ...auth, "Content-Type": "application/json" },
      body: JSON.stringify({ hotelId, roomTypeId, checkIn: day(75), checkOut: day(77), rooms: 1, adults: 2, children: 0, guestName: `Thử tải ${index}`, guestPhone: "0901111222", useMeGoPoints: false }),
      acceptStatus: (status) => status < 500, // 400/409: trùng đơn hoặc hết phòng, là kết quả đúng; 5xx mới là lỗi
    });
    await think();
  }
  while (Date.now() < deadline) {
    await hit("trang chủ", "/");
    await think();
    await hit("điểm đến", "/api/destinations");
    await think();
    await hit("danh sách khách sạn", "/api/hotels");
    await think();
    await hit("tiện ích", "/api/amenities");
    await think();
    if (auth) {
      await hit("thông báo (cần đăng nhập)", "/api/customer/notifications", { headers: auth });
      await think();
    }
  }
}

const percentile = (sorted, p) => (sorted.length === 0 ? 0 : sorted[Math.min(sorted.length - 1, Math.ceil((p / 100) * sorted.length) - 1)]);

console.log(`Kiểm tải ${baseUrl}: ${users} người dùng ảo trong ${durationSec} giây${login ? " (có đăng nhập)" : ""}...`);
const started = Date.now();
await Promise.all(Array.from({ length: users }, (_, i) => virtualUser(i)));
const elapsed = (Date.now() - started) / 1000;

const all = Object.values(stats).flatMap((s) => s.ms).sort((a, b) => a - b);
const totalErrors = Object.values(stats).reduce((n, s) => n + s.errors, 0);
if (all.length === 0) {
  console.error("Không có yêu cầu nào hoàn tất.");
  process.exit(2);
}

const pad = (text, n) => String(text).padEnd(n);
console.log("\n" + pad("Thao tác", 30) + pad("Số lượt", 9) + pad("Lỗi", 6) + pad("p50 ms", 9) + pad("p95 ms", 9) + "p99 ms");
for (const [name, s] of Object.entries(stats)) {
  const sorted = [...s.ms].sort((a, b) => a - b);
  console.log(pad(name, 30) + pad(sorted.length, 9) + pad(s.errors, 6) + pad(Math.round(percentile(sorted, 50)), 9) + pad(Math.round(percentile(sorted, 95)), 9) + Math.round(percentile(sorted, 99)));
}
const p95 = percentile(all, 95);
const errorPct = (totalErrors * 100) / all.length;
console.log(`\nTổng: ${all.length} yêu cầu, ${(all.length / elapsed).toFixed(1)} yêu cầu/giây, lỗi ${errorPct.toFixed(2)}%, p50 ${Math.round(percentile(all, 50))} ms, p95 ${Math.round(p95)} ms, p99 ${Math.round(percentile(all, 99))} ms`);

const pass = p95 <= maxP95 && errorPct <= maxErrorPct;
console.log(pass ? `ĐẠT (p95 <= ${maxP95} ms, lỗi <= ${maxErrorPct}%)` : `KHÔNG ĐẠT (ngưỡng: p95 <= ${maxP95} ms, lỗi <= ${maxErrorPct}%)`);
process.exit(pass ? 0 : 1);
