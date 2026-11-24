import { useEffect, useMemo, useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { toast } from "react-toastify";
import AccountBalanceOutlined from "@mui/icons-material/AccountBalanceOutlined";
import LockOutlined from "@mui/icons-material/LockOutlined";
import SendOutlined from "@mui/icons-material/SendOutlined";
import { useAppSelector } from "../../../stores/store";
import LoadError from "../components/shared/LoadError";
import partnerFinanceApi, { maskAccount } from "../services/partnerFinanceApi";
import type { PayoutDto, PayoutStatus, WalletSummaryDto } from "../types/backend.types";
import { formatDate, formatTime, formatVnd } from "../utils/formatters";

const STATUS_META: Record<PayoutStatus, { label: string; className: string }> = {
  PENDING: { label: "Chờ duyệt", className: "bg-amber-50 text-amber-700 dark:bg-amber-400/15 dark:text-amber-300" },
  APPROVED: { label: "Đang chuyển khoản", className: "bg-blue-50 text-[#004CCD] dark:bg-blue-500/20 dark:text-blue-300" },
  PAID: { label: "Đã chuyển", className: "bg-emerald-50 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300" },
  REJECTED: { label: "Từ chối / đã hủy", className: "bg-slate-100 text-slate-600 dark:bg-white/10" },
};

type Tab = "ALL" | PayoutStatus;

interface LoadState {
  key: number;
  wallet: WalletSummaryDto | null;
  payouts: PayoutDto[];
  error: string | null;
}

const PayoutForm = ({ wallet, onCreated }: { wallet: WalletSummaryDto; onCreated: () => void }) => {
  const [amount, setAmount] = useState("");
  const [note, setNote] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const remainingToday = wallet.dailyLimit - wallet.requestedToday;
  const maxAmount = Math.max(0, Math.min(wallet.availableBalance, remainingToday));
  const value = Number(amount);
  const { account } = wallet;

  const validate = (): string | null => {
    if (!account.bankAccountNumber) return "Hồ sơ chưa có tài khoản ngân hàng nhận tiền.";
    if (amount.trim() === "" || !Number.isInteger(value)) return "Nhập số tiền là số nguyên (VND).";
    if (value < wallet.minPayout) return `Số tiền rút tối thiểu ${formatVnd(wallet.minPayout)}.`;
    if (value > wallet.availableBalance) return `Vượt số dư khả dụng (${formatVnd(wallet.availableBalance)}).`;
    if (value > remainingToday) return `Vượt hạn mức còn lại hôm nay (${formatVnd(remainingToday)}).`;
    return null;
  };

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    const problem = validate();
    if (problem) return setError(problem);
    if (!window.confirm(`Rút ${formatVnd(value)} về ${account.bankName} ${maskAccount(account.bankAccountNumber)} (${account.bankAccountHolder})?`)) return;
    setSaving(true);
    try {
      const payout = await partnerFinanceApi.createPayout({ amount: value, note });
      toast.success(`Đã tạo lệnh ${payout.code}, chờ MeGo duyệt.`);
      setAmount("");
      setNote("");
      setError(null);
      onCreated();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Không tạo được lệnh rút tiền.");
    } finally {
      setSaving(false);
    }
  };

  const quick = [10_000_000, 20_000_000].filter((item) => item <= maxAmount);

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-3 rounded-3xl border border-slate-200/80 bg-white p-5">
      <h2 className="text-base font-bold text-slate-900">Tạo lệnh rút tiền</h2>
      <label className="block text-sm font-semibold text-slate-700">
        <span className="flex justify-between">Số tiền muốn rút <span className="text-xs font-normal text-slate-500">Tối thiểu {formatVnd(wallet.minPayout)}</span></span>
        <div className="relative mt-1.5">
          <input
            type="number"
            inputMode="numeric"
            min={wallet.minPayout}
            max={maxAmount}
            step={100_000}
            value={amount}
            onChange={(event) => { setAmount(event.target.value); setError(null); }}
            placeholder="VD: 10000000"
            className={`w-full rounded-xl border py-2.5 pl-3 pr-14 text-lg font-bold outline-none focus:ring-2 ${error ? "border-red-400 focus:ring-red-200" : "border-slate-200 bg-slate-50/60 focus:border-[#1677FF] focus:bg-white focus:ring-blue-100"}`}
          />
          <span className="pointer-events-none absolute right-3 top-1/2 -translate-y-1/2 text-sm font-semibold text-slate-400">VND</span>
        </div>
      </label>
      {amount && Number.isFinite(value) && value > 0 && <p className="text-xs text-slate-500">= {formatVnd(value)}</p>}
      <div className="flex flex-wrap gap-1.5">
        {quick.map((item) => (
          <button key={item} type="button" onClick={() => { setAmount(String(item)); setError(null); }} className="rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:border-blue-300">{formatVnd(item)}</button>
        ))}
        {maxAmount >= wallet.minPayout && (
          <button type="button" onClick={() => { setAmount(String(Math.floor(maxAmount / 1000) * 1000)); setError(null); }} className="rounded-lg bg-blue-50 px-2.5 py-1 text-xs font-semibold text-[#1677FF] hover:bg-blue-100 dark:bg-blue-500/15">
            Rút tối đa: {formatVnd(Math.floor(maxAmount / 1000) * 1000)}
          </button>
        )}
      </div>
      <label className="block text-sm font-semibold text-slate-700">
        Ghi chú (không bắt buộc)
        <textarea value={note} onChange={(event) => setNote(event.target.value)} maxLength={200} rows={2} placeholder="VD: Rút doanh thu nửa đầu tháng" className="mt-1.5 w-full resize-y rounded-xl border border-slate-200 bg-slate-50/60 px-3 py-2 text-sm font-normal outline-none focus:border-[#1677FF] focus:bg-white" />
      </label>
      <dl className="space-y-1 rounded-2xl bg-slate-50 p-3 text-xs text-slate-600 dark:bg-white/5">
        <div className="flex justify-between"><dt>Phí rút tiền</dt><dd className="font-semibold text-emerald-600">Miễn phí</dd></div>
        <div className="flex justify-between"><dt>Hạn mức còn lại hôm nay</dt><dd className="font-semibold text-slate-800">{formatVnd(Math.max(0, remainingToday))}</dd></div>
        <div className="flex justify-between"><dt>Xử lý</dt><dd className="text-right font-semibold text-slate-800">MeGo duyệt trong 1 ngày làm việc</dd></div>
      </dl>
      {error && <p role="alert" className="text-sm font-semibold text-red-500">{error}</p>}
      <button type="submit" disabled={saving || maxAmount < wallet.minPayout} className="flex w-full items-center justify-center gap-2 rounded-xl bg-[#004CCD] px-4 py-3 text-sm font-semibold text-white hover:bg-[#003db3] disabled:cursor-not-allowed disabled:opacity-50">
        {saving ? <span className="h-4 w-4 animate-spin rounded-full border-2 border-white border-t-transparent" /> : <SendOutlined sx={{ fontSize: 18 }} />}
        Gửi yêu cầu rút tiền
      </button>
      {maxAmount < wallet.minPayout && <p className="text-xs text-slate-500">Số dư khả dụng chưa đủ mức rút tối thiểu.</p>}
    </form>
  );
};

const PayoutsContent = () => {
  const [requestId, setRequestId] = useState(1);
  const [state, setState] = useState<LoadState>({ key: 0, wallet: null, payouts: [], error: null });
  const [tab, setTab] = useState<Tab>("ALL");
  const [busyId, setBusyId] = useState<number | null>(null);

  useEffect(() => {
    let cancelled = false;
    Promise.all([partnerFinanceApi.getWallet(), partnerFinanceApi.listPayouts()])
      .then(([wallet, payouts]) => { if (!cancelled) setState({ key: requestId, wallet, payouts, error: null }); })
      .catch((error: unknown) => { if (!cancelled) setState({ key: requestId, wallet: null, payouts: [], error: error instanceof Error ? error.message : "Không tải được dữ liệu dòng tiền." }); });
    return () => { cancelled = true; };
  }, [requestId]);

  const reload = () => setRequestId((id) => id + 1);
  const visible = useMemo(() => state.payouts.filter((item) => tab === "ALL" || item.status === tab), [state.payouts, tab]);

  const cancel = async (payout: PayoutDto) => {
    if (!window.confirm(`Hủy lệnh ${payout.code} (${formatVnd(payout.amount)})? Số tiền sẽ được trả lại số dư khả dụng.`)) return;
    setBusyId(payout.id);
    try {
      await partnerFinanceApi.cancelPayout(payout.id);
      toast.success(`Đã hủy lệnh ${payout.code}.`);
      reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : "Không hủy được lệnh.");
    } finally {
      setBusyId(null);
    }
  };

  if (state.error && state.key === requestId) return <LoadError message={state.error} onRetry={reload} />;
  if (!state.wallet) return <div className="h-96 animate-pulse rounded-3xl bg-white" aria-busy="true" aria-label="Đang tải dòng tiền" />;

  const { wallet } = state;
  const counts = (status: PayoutStatus) => state.payouts.filter((item) => item.status === status).length;
  const TABS: Array<{ value: Tab; label: string; count: number }> = [
    { value: "ALL", label: "Tất cả", count: state.payouts.length },
    { value: "PENDING", label: "Chờ duyệt", count: counts("PENDING") },
    { value: "APPROVED", label: "Đang chuyển", count: counts("APPROVED") },
    { value: "PAID", label: "Đã chuyển", count: counts("PAID") },
    { value: "REJECTED", label: "Từ chối / hủy", count: counts("REJECTED") },
  ];

  return (
    <div className="space-y-5">
      <section className="flex flex-col gap-2 rounded-3xl border border-slate-200/80 bg-white p-5 sm:flex-row sm:items-center sm:justify-between sm:p-6">
        <div>
          <h1 className="text-2xl font-extrabold tracking-tight text-slate-900 sm:text-[28px]">Dòng tiền & rút tiền</h1>
          <p className="mt-1 text-sm text-slate-500">Tổng hợp mọi cơ sở của bạn · hạn mức rút {formatVnd(wallet.dailyLimit)}/ngày</p>
        </div>
        <Link to="/partner/revenue" className="self-start rounded-xl border border-slate-200 px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 sm:self-auto">Xem báo cáo doanh thu</Link>
      </section>

      <div className="grid grid-cols-1 gap-5 xl:grid-cols-[minmax(0,1fr)_360px]">
        <section className="min-w-0 rounded-3xl border border-slate-200/80 bg-white">
          <div className="space-y-3 p-5 sm:p-6">
            <h2 className="text-lg font-bold text-slate-900">Lịch sử lệnh rút tiền</h2>
            <div role="tablist" aria-label="Lọc theo trạng thái lệnh" className="-mx-1 flex gap-1 overflow-x-auto px-1 pb-1">
              {TABS.map((item) => (
                <button key={item.value} type="button" role="tab" aria-selected={tab === item.value} onClick={() => setTab(item.value)} className={`whitespace-nowrap rounded-xl px-3 py-1.5 text-sm font-semibold ${tab === item.value ? "bg-[#1677FF] text-white" : "text-slate-600 hover:bg-slate-100"}`}>
                  {item.label} <span className="text-xs opacity-75">({item.count})</span>
                </button>
              ))}
            </div>
          </div>
          {visible.length === 0 ? (
            <p className="border-t border-slate-100 px-6 py-10 text-center text-sm text-slate-500">Chưa có lệnh rút tiền nào.</p>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[720px] text-left text-sm">
                <thead className="bg-slate-50 text-[11px] font-bold uppercase tracking-wider text-slate-500 dark:bg-white/5">
                  <tr>
                    <th scope="col" className="px-5 py-3">Mã lệnh & thời gian</th>
                    <th scope="col" className="px-4 py-3 text-right">Số tiền</th>
                    <th scope="col" className="px-4 py-3">Tài khoản nhận</th>
                    <th scope="col" className="px-4 py-3">Trạng thái</th>
                    <th scope="col" className="px-5 py-3">Mã giao dịch / ghi chú</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {visible.map((payout) => (
                    <tr key={payout.id}>
                      <td className="px-5 py-3">
                        <p className="whitespace-nowrap font-bold text-slate-900">#{payout.code}</p>
                        <p className="text-xs text-slate-500">{formatTime(payout.requestedAt)} {formatDate(payout.requestedAt)}</p>
                      </td>
                      <td className="whitespace-nowrap px-4 py-3 text-right font-bold text-slate-900">{formatVnd(payout.amount)}</td>
                      <td className="px-4 py-3 text-slate-700">{payout.bankName}<span className="block text-xs text-slate-500">{payout.bankAccountMasked}</span></td>
                      <td className="px-4 py-3">
                        <span className={`whitespace-nowrap rounded-full px-2.5 py-1 text-xs font-bold ${STATUS_META[payout.status].className}`}>{STATUS_META[payout.status].label}</span>
                        {payout.processedAt && payout.status !== "PENDING" && <span className="mt-1 block text-[11px] text-slate-500">{formatTime(payout.processedAt)} {formatDate(payout.processedAt)}</span>}
                      </td>
                      <td className="max-w-[240px] px-5 py-3 text-xs text-slate-600">
                        {payout.referenceCode && <p className="font-mono text-slate-800">{payout.referenceCode}</p>}
                        {payout.rejectReason && <p className="text-red-600 dark:text-red-400">{payout.rejectReason}</p>}
                        {payout.note && <p className="line-clamp-2">{payout.note}</p>}
                        {payout.status === "PENDING" && (
                          <button type="button" disabled={busyId === payout.id} onClick={() => { void cancel(payout); }} className="mt-1 font-semibold text-red-600 hover:underline disabled:opacity-50">Hủy lệnh</button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>

        <aside className="space-y-5 xl:sticky xl:top-24 xl:self-start">
          <section className="rounded-3xl bg-gradient-to-br from-[#004CCD] to-[#1677FF] p-5 text-white shadow-lg shadow-blue-500/20">
            <p className="text-sm font-semibold text-blue-100">Số dư khả dụng</p>
            <p className="mt-1 text-3xl font-extrabold">{formatVnd(Math.max(0, wallet.availableBalance))}</p>
            {wallet.availableBalance < 0 && <p className="mt-1 text-xs font-semibold text-amber-200">Đang nợ hoa hồng {formatVnd(-wallet.availableBalance)} từ các đơn trả tại khách sạn.</p>}
            <dl className="mt-4 grid grid-cols-2 gap-3 text-xs">
              <div><dt className="text-blue-100">MeGo đang giữ (chờ khách trả phòng)</dt><dd className="text-sm font-bold">{formatVnd(wallet.heldBalance)}</dd></div>
              <div><dt className="text-blue-100">Lệnh đang xử lý</dt><dd className="text-sm font-bold">{formatVnd(wallet.inProgressPayouts)}</dd></div>
              <div className="col-span-2"><dt className="text-blue-100">Đã giải ngân tháng này</dt><dd className="text-sm font-bold">{formatVnd(wallet.paidThisMonth)}</dd></div>
            </dl>
            <p className="mt-3 text-xs text-blue-100">Khách trả phòng xong, MeGo tự động chuyển doanh thu (đã trừ hoa hồng) vào tài khoản nhận tiền bên dưới.</p>
          </section>

          <section className="rounded-3xl border border-slate-200/80 bg-white p-5">
            <h2 className="mb-3 flex items-center gap-2 text-base font-bold text-slate-900"><AccountBalanceOutlined className="text-[#1677FF]" /> Tài khoản nhận tiền</h2>
            {wallet.account.bankAccountNumber ? (
              <div className="text-sm">
                <p className="font-bold text-slate-900">{wallet.account.bankName} · {maskAccount(wallet.account.bankAccountNumber)}</p>
                <p className="text-slate-600">{wallet.account.bankAccountHolder}</p>
              </div>
            ) : (
              <p className="text-sm text-amber-700">Hồ sơ đối tác chưa có tài khoản ngân hàng.</p>
            )}
            <p className="mt-3 text-xs text-slate-500">
              Đổi tài khoản cần MeGo xác minh lại chủ tài khoản. <Link to={`/partner/support?category=ACCOUNT&subject=${encodeURIComponent("Đổi tài khoản ngân hàng nhận tiền")}`} className="font-semibold text-[#1677FF] hover:underline">Gửi yêu cầu hỗ trợ</Link>
            </p>
          </section>

          <PayoutForm key={state.key} wallet={wallet} onCreated={reload} />
        </aside>
      </div>
    </div>
  );
};

export const PartnerPayoutsPage = () => {
  const role = useAppSelector((state) => state.auth.user?.role);

  useEffect(() => {
    document.title = "Dòng tiền & rút tiền | MeGo Partner";
  }, []);

  if (role !== "PARTNER") {
    return (
      <div className="mx-auto flex max-w-lg flex-col items-center gap-3 rounded-3xl border border-slate-200/80 bg-white px-8 py-14 text-center">
        <span className="flex h-14 w-14 items-center justify-center rounded-2xl bg-amber-50 text-amber-600"><LockOutlined sx={{ fontSize: 30 }} /></span>
        <h1 className="text-xl font-extrabold text-slate-900">Chỉ chủ cơ sở được xem dòng tiền</h1>
        <p className="text-sm text-slate-500">Quyền rút tiền không cấp cho tài khoản nhân viên. Bạn vẫn xem được báo cáo doanh thu nếu được phân quyền.</p>
      </div>
    );
  }
  return <PayoutsContent />;
};

export default PartnerPayoutsPage;
