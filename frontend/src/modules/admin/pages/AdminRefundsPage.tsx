import { useCallback, useEffect, useMemo, useState } from "react";
import { Button, Dialog, DialogActions, DialogContent, DialogTitle, MenuItem, Select, TextField } from "@mui/material";
import { ContentCopyOutlined } from "@mui/icons-material";
import { toast } from "react-toastify";
import { completeAdminRefund, listAdminRefunds, type AdminRefund } from "../services/adminRefundApi";
import { formatVnd } from "../../customer/utils/formatters";
import { exportRefundsToExcel } from "../../../utils/excelExport";

type Filter = "PENDING" | "DONE" | "ALL";

const formatDateTime = (value?: string | null) => (value ? new Date(value).toLocaleString("vi-VN") : "—");

/**
 * Hoàn tiền cho khách: khách trả tiền cho MeGo nên khi khách sạn duyệt hủy kèm số tiền hoàn, MeGo phải chuyển trả khách.
 * Admin chuyển tiền rồi nhập mã tham chiếu để đóng khoản hoàn; khách được thông báo.
 */
export default function AdminRefundsPage() {
  const [filter, setFilter] = useState<Filter>("PENDING");
  const [items, setItems] = useState<AdminRefund[]>([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState("");
  const [target, setTarget] = useState<AdminRefund | null>(null);
  const [reference, setReference] = useState("");
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      setItems(await listAdminRefunds(filter));
    } catch (err) {
      toast.error(err instanceof Error ? err.message : "Không tải được danh sách hoàn tiền.");
    } finally {
      setLoading(false);
    }
  }, [filter]);

  useEffect(() => {
    let active = true;
    void listAdminRefunds(filter)
      .then((data) => {
        if (active) setItems(data);
      })
      .catch((err) => {
        if (active) toast.error(err instanceof Error ? err.message : "Không tải được danh sách hoàn tiền.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [filter]);

  const submit = async () => {
    if (!target) return;
    if (!reference.trim()) {
      toast.error("Vui lòng nhập mã tham chiếu giao dịch hoàn tiền.");
      return;
    }
    setBusy(true);
    try {
      await completeAdminRefund(target.bookingId, reference.trim());
      toast.success(`Đã hoàn ${formatVnd(target.refundAmount)} cho đơn ${target.bookingCode}.`);
      setTarget(null);
      setReference("");
      window.dispatchEvent(new Event("mego_admin_counts_changed")); // cập nhật badge ở thanh bên
      await load();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : "Không xác nhận được việc hoàn tiền.");
    } finally {
      setBusy(false);
    }
  };

  const copyText = (val: string, label: string) => {
    void navigator.clipboard.writeText(val);
    toast.info(`Đã sao chép ${label}: ${val}`);
  };

  const filteredItems = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return items;
    return items.filter(
      (it) =>
        it.bookingCode.toLowerCase().includes(q) ||
        (it.customerName && it.customerName.toLowerCase().includes(q)) ||
        (it.customerEmail && it.customerEmail.toLowerCase().includes(q)) ||
        (it.customerPhone && it.customerPhone.includes(q)) ||
        (it.hotelName && it.hotelName.toLowerCase().includes(q)) ||
        (it.accountNo && it.accountNo.includes(q))
    );
  }, [items, search]);

  const pendingTotal = items.filter((item) => item.status === "PENDING").reduce((sum, item) => sum + item.refundAmount, 0);

  const handleExportExcel = async () => {
    try {
      if (filteredItems.length === 0) {
        toast.warning("Không có dữ liệu hoàn tiền nào để xuất!");
        return;
      }
      const filterLabel = filter === "PENDING" ? "Chờ hoàn" : filter === "DONE" ? "Đã hoàn" : "Tất cả trạng thái";
      const success = await exportRefundsToExcel({
        items: filteredItems.map((it) => ({
          bookingId: it.bookingId,
          bookingCode: it.bookingCode,
          customerName: it.customerName || "-",
          customerPhone: it.customerPhone || undefined,
          customerEmail: it.customerEmail || undefined,
          bankName: it.bankName || "-",
          accountNumber: it.accountNo || "-",
          accountHolder: it.accountName || "-",
          hotelName: it.hotelName || "-",
          totalPaid: it.paidAmount || 0,
          refundAmount: it.refundAmount || 0,
          retainedAmount: it.retainedAmount || 0,
          statusLabel: it.status === "PENDING" ? "Chờ hoàn tiền" : "Đã hoàn tất",
          reason: it.cancellationReason || undefined,
          createdAt: it.approvedAt ? formatDateTime(it.approvedAt) : "-",
          refundCode: it.referenceCode || undefined,
        })),
        filterLabel: search.trim() ? `${filterLabel} (Tìm kiếm: "${search.trim()}")` : filterLabel,
        saveLocation: "downloads",
      });
      if (success) {
        toast.success(`Đã xuất báo cáo Excel (.xlsx) danh sách ${filteredItems.length} khoản hoàn tiền thành công!`);
      }
    } catch (err) {
      console.error("Lỗi xuất file Excel hoàn tiền:", err);
      toast.error("Không thể xuất file báo cáo Excel lúc này.");
    }
  };

  return (
    <div className="space-y-5 p-4 sm:p-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-slate-900">Hoàn tiền cho khách</h1>
          <p className="text-sm text-slate-500">
            Khách sạn duyệt hủy và nhập số tiền hoàn; MeGo chuyển trả khách từ khoản đang giữ rồi đóng khoản hoàn tại đây.
          </p>
        </div>
        <div className="flex items-center gap-2 flex-wrap">
          <TextField
            size="small"
            placeholder="Tìm theo mã đơn, tên khách, SĐT, STK..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            sx={{ minWidth: 260 }}
          />
          <Select size="small" value={filter} onChange={(e) => { setLoading(true); setFilter(e.target.value as Filter); }}>
            <MenuItem value="PENDING">Chờ hoàn</MenuItem>
            <MenuItem value="DONE">Đã hoàn</MenuItem>
            <MenuItem value="ALL">Tất cả</MenuItem>
          </Select>
          <button
            type="button"
            onClick={handleExportExcel}
            className="px-3.5 py-2 bg-white hover:bg-slate-50 text-slate-700 border border-slate-200 text-xs font-bold rounded-xl shadow-2xs transition-colors flex items-center gap-1.5 whitespace-nowrap cursor-pointer"
            title="Tải file báo cáo Microsoft Excel (.xlsx) chuẩn về máy"
          >
            <span>📥</span>
            <span>Xuất Excel (.xlsx)</span>
          </button>
        </div>
      </div>

      {filter !== "DONE" && (
        <div className="rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900 flex items-center justify-between flex-wrap gap-2">
          <div>
            Đang chờ hoàn: <b>{items.filter((item) => item.status === "PENDING").length}</b> khoản · Tổng tiền MeGo cần hoàn:{" "}
            <b className="text-blue-700">{formatVnd(pendingTotal)}</b>
          </div>
          <span className="text-xs bg-amber-200/60 px-2.5 py-1 rounded-lg font-medium text-amber-900">
            SLA đối soát: Hoàn tiền trong 24h - 48h làm việc
          </span>
        </div>
      )}

      <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
        <table className="min-w-full text-left text-sm">
          <thead className="bg-slate-50 text-xs uppercase text-slate-500">
            <tr>
              <th className="px-4 py-3">Đơn</th>
              <th className="px-4 py-3">Khách hàng</th>
              <th className="px-4 py-3">Tài khoản nhận hoàn</th>
              <th className="px-4 py-3">Khách sạn</th>
              <th className="px-4 py-3 text-right">Đã trả</th>
              <th className="px-4 py-3 text-right">Phải hoàn</th>
              <th className="px-4 py-3 text-right">KS giữ lại</th>
              <th className="px-4 py-3">Duyệt hủy</th>
              <th className="px-4 py-3">Trạng thái</th>
              <th className="px-4 py-3 text-right">Hành động</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {loading && (
              <tr><td colSpan={10} className="px-4 py-8 text-center text-slate-500">Đang tải danh sách hoàn tiền...</td></tr>
            )}
            {!loading && filteredItems.length === 0 && (
              <tr><td colSpan={10} className="px-4 py-8 text-center text-slate-500">Không có khoản hoàn tiền nào phù hợp.</td></tr>
            )}
            {filteredItems.map((item) => (
              <tr key={item.bookingId} className="align-top hover:bg-slate-50/70 transition-colors">
                <td className="px-4 py-3 font-semibold text-slate-900 font-mono">
                  {item.bookingCode}
                  <p className="text-[11px] font-sans font-normal text-slate-500 mt-0.5">{item.paymentMethod || "VNPay"}</p>
                </td>
                <td className="px-4 py-3">
                  <p className="font-medium text-slate-800">{item.customerName || "—"}</p>
                  <p className="text-xs text-slate-500">{item.customerEmail}</p>
                  {item.customerPhone && (
                    <p className="text-xs font-semibold text-slate-600 mt-0.5">📞 {item.customerPhone}</p>
                  )}
                </td>
                <td className="px-4 py-3">
                  {item.bankName || item.accountNo ? (
                    <div className="rounded-lg bg-slate-50 p-2 text-xs border border-slate-200">
                      <p className="font-semibold text-slate-800">{item.bankName || "Ngân hàng"}</p>
                      <div className="flex items-center gap-1 mt-0.5">
                        <span className="font-mono text-blue-600 font-bold">{item.accountNo}</span>
                        {item.accountNo && (
                          <button
                            type="button"
                            onClick={() => copyText(item.accountNo!, "Số tài khoản")}
                            className="text-slate-400 hover:text-blue-600 cursor-pointer"
                            title="Sao chép STK"
                          >
                            <ContentCopyOutlined sx={{ fontSize: 13 }} />
                          </button>
                        )}
                      </div>
                      {item.accountName && (
                        <p className="text-[11px] text-slate-500 uppercase mt-0.5">{item.accountName}</p>
                      )}
                    </div>
                  ) : (
                    <div className="text-xs text-slate-500">
                      <span className="rounded bg-slate-100 px-1.5 py-0.5 font-medium text-slate-600">
                        Cổng gốc: {item.paymentMethod || "VNPay"}
                      </span>
                    </div>
                  )}
                </td>
                <td className="px-4 py-3 text-slate-700 min-w-[140px] max-w-[200px]">
                  {item.hotelName}
                </td>
                <td className="px-4 py-3 text-right text-slate-600">{formatVnd(item.paidAmount)}</td>
                <td className="px-4 py-3 text-right font-bold text-[#0F62FE]">{formatVnd(item.refundAmount)}</td>
                <td className="px-4 py-3 text-right text-slate-500">{formatVnd(item.retainedAmount)}</td>
                <td className="px-4 py-3 text-xs text-slate-600 min-w-[220px]">
                  <span className="font-medium text-slate-700">{formatDateTime(item.approvedAt)}</span>
                  {item.cancellationReason && (
                    <div className="mt-1 rounded bg-slate-50 p-1.5 border border-slate-200/60">
                      <span className="font-semibold text-slate-700">Lý do khách:</span>{" "}
                      <span className="text-slate-600">{item.cancellationReason}</span>
                    </div>
                  )}
                  {item.hotelNote && (
                    <div className="mt-1 rounded bg-blue-50/60 p-1.5 border border-blue-100 text-blue-900">
                      <span className="font-semibold text-blue-800">Ghi chú KS:</span>{" "}
                      <span>{item.hotelNote}</span>
                    </div>
                  )}
                </td>
                <td className="px-4 py-3">
                  {item.status === "PENDING" ? (
                    <span className="rounded-full bg-amber-100 px-2.5 py-1 text-xs font-semibold text-amber-800">Chờ hoàn</span>
                  ) : (
                    <div>
                      <span className="rounded-full bg-emerald-100 px-2.5 py-1 text-xs font-semibold text-emerald-800">Đã hoàn</span>
                      <p className="mt-1 text-xs text-slate-500">{formatDateTime(item.completedAt)}</p>
                      {item.referenceCode && (
                        <p className="text-xs font-mono text-slate-600 mt-0.5 truncate max-w-[140px]" title={item.referenceCode}>
                          Mã: {item.referenceCode}
                        </p>
                      )}
                    </div>
                  )}
                </td>
                <td className="px-4 py-3 text-right">
                  {item.status === "PENDING" && (
                    <Button
                      size="small"
                      variant="contained"
                      onClick={() => {
                        setTarget(item);
                        setReference("");
                      }}
                      sx={{ textTransform: "none", borderRadius: "8px", fontWeight: "bold" }}
                    >
                      Xác nhận đã hoàn
                    </Button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <Dialog open={Boolean(target)} onClose={() => !busy && setTarget(null)} fullWidth maxWidth="sm">
        <DialogTitle className="font-bold">Xác nhận chuyển tiền hoàn cho khách</DialogTitle>
        <DialogContent>
          {target && (
            <div className="space-y-3 pt-1 text-sm text-slate-700">
              <div className="rounded-xl border border-blue-100 bg-blue-50/70 p-3 space-y-1.5 text-xs">
                <div className="flex justify-between">
                  <span className="text-slate-500">Mã đơn đặt:</span>
                  <span className="font-mono font-bold text-slate-800">{target.bookingCode}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-500">Khách hàng nhận:</span>
                  <span className="font-bold text-slate-800">
                    {target.customerName || "Khách"} {target.customerPhone ? `(${target.customerPhone})` : ""}
                  </span>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-500">Tài khoản nhận tiền:</span>
                  <span className="font-semibold text-slate-800">
                    {target.bankName
                      ? `${target.bankName} - ${target.accountNo} (${target.accountName || ""})`
                      : `Cổng gốc: ${target.paymentMethod || "VNPay"}`}
                  </span>
                </div>
                <div className="flex justify-between items-center pt-1 border-t border-blue-200">
                  <span className="text-slate-700 font-semibold">Số tiền cần hoàn trả:</span>
                  <span className="text-lg font-black text-[#0F62FE]">{formatVnd(target.refundAmount)}</span>
                </div>
              </div>

              <div className="flex items-center justify-between">
                <label className="text-xs font-semibold text-slate-700">Mã giao dịch / Mã tham chiếu ngân hàng:</label>
                <button
                  type="button"
                  onClick={() => setReference(`VNPAY-REF-${Date.now().toString().slice(-8)}`)}
                  className="text-xs text-[#0F62FE] hover:underline cursor-pointer font-medium"
                >
                  ⚡ Tạo mã mẫu nhanh
                </button>
              </div>

              <TextField
                autoFocus
                fullWidth
                size="small"
                placeholder="Ví dụ: FT2611250912 hoặc VNPAY-REF-8912"
                value={reference}
                onChange={(e) => setReference(e.target.value)}
                slotProps={{ htmlInput: { maxLength: 100 } }}
              />
              <p className="text-xs text-slate-500">
                Khách hàng sẽ nhận được thông báo kèm mã tham chiếu này để đối soát trên Internet Banking. Thao tác không thể hoàn tác.
              </p>
            </div>
          )}
        </DialogContent>
        <DialogActions sx={{ px: 3, pb: 2.5 }}>
          <Button onClick={() => setTarget(null)} disabled={busy} sx={{ textTransform: "none" }}>
            Hủy bỏ
          </Button>
          <Button
            variant="contained"
            onClick={() => void submit()}
            disabled={busy || !reference.trim()}
            sx={{ textTransform: "none", fontWeight: "bold" }}
          >
            {busy ? "Đang xử lý..." : "Xác nhận & Cập nhật"}
          </Button>
        </DialogActions>
      </Dialog>
    </div>
  );
}
