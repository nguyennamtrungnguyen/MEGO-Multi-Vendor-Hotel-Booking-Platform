import { useCallback, useEffect, useState } from "react";
import { Button, Dialog, DialogActions, DialogContent, DialogTitle, MenuItem, Select, TextField } from "@mui/material";
import { toast } from "react-toastify";
import { completeAdminRefund, listAdminRefunds, type AdminRefund } from "../services/adminRefundApi";
import { formatVnd } from "../../customer/utils/formatters";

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

  const pendingTotal = items.filter((item) => item.status === "PENDING").reduce((sum, item) => sum + item.refundAmount, 0);

  return (
    <div className="space-y-5 p-4 sm:p-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-slate-900">Hoàn tiền cho khách</h1>
          <p className="text-sm text-slate-500">
            Khách sạn duyệt hủy và nhập số tiền hoàn; MeGo chuyển trả khách từ khoản đang giữ rồi đóng khoản hoàn tại đây.
          </p>
        </div>
        <Select size="small" value={filter} onChange={(e) => { setLoading(true); setFilter(e.target.value as Filter); }}>
          <MenuItem value="PENDING">Chờ hoàn</MenuItem>
          <MenuItem value="DONE">Đã hoàn</MenuItem>
          <MenuItem value="ALL">Tất cả</MenuItem>
        </Select>
      </div>

      {filter !== "DONE" && (
        <div className="rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
          Đang chờ hoàn: <b>{items.filter((item) => item.status === "PENDING").length}</b> khoản · tổng <b>{formatVnd(pendingTotal)}</b>
        </div>
      )}

      <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white">
        <table className="min-w-full text-left text-sm">
          <thead className="bg-slate-50 text-xs uppercase text-slate-500">
            <tr>
              <th className="px-4 py-3">Đơn</th>
              <th className="px-4 py-3">Khách</th>
              <th className="px-4 py-3">Khách sạn</th>
              <th className="px-4 py-3 text-right">Đã trả</th>
              <th className="px-4 py-3 text-right">Phải hoàn</th>
              <th className="px-4 py-3 text-right">KS giữ lại</th>
              <th className="px-4 py-3">Duyệt hủy</th>
              <th className="px-4 py-3">Trạng thái</th>
              <th className="px-4 py-3" />
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {loading && (
              <tr><td colSpan={9} className="px-4 py-8 text-center text-slate-500">Đang tải...</td></tr>
            )}
            {!loading && items.length === 0 && (
              <tr><td colSpan={9} className="px-4 py-8 text-center text-slate-500">Không có khoản hoàn tiền nào.</td></tr>
            )}
            {items.map((item) => (
              <tr key={item.bookingId} className="align-top">
                <td className="px-4 py-3 font-semibold text-slate-900">{item.bookingCode}</td>
                <td className="px-4 py-3">
                  <p className="font-medium text-slate-800">{item.customerName || "—"}</p>
                  <p className="text-xs text-slate-500">{item.customerEmail}</p>
                </td>
                <td className="px-4 py-3 text-slate-700">{item.hotelName}</td>
                <td className="px-4 py-3 text-right">{formatVnd(item.paidAmount)}</td>
                <td className="px-4 py-3 text-right font-bold text-[#0F62FE]">{formatVnd(item.refundAmount)}</td>
                <td className="px-4 py-3 text-right text-slate-600">{formatVnd(item.retainedAmount)}</td>
                <td className="px-4 py-3 text-xs text-slate-600">
                  {formatDateTime(item.approvedAt)}
                  {item.cancellationReason && <p className="mt-1 max-w-[220px] text-slate-500">Lý do khách: {item.cancellationReason}</p>}
                  {item.hotelNote && <p className="mt-1 max-w-[220px] text-slate-500">Ghi chú KS: {item.hotelNote}</p>}
                </td>
                <td className="px-4 py-3">
                  {item.status === "PENDING" ? (
                    <span className="rounded-full bg-amber-100 px-2.5 py-1 text-xs font-semibold text-amber-800">Chờ hoàn</span>
                  ) : (
                    <div>
                      <span className="rounded-full bg-emerald-100 px-2.5 py-1 text-xs font-semibold text-emerald-800">Đã hoàn</span>
                      <p className="mt-1 text-xs text-slate-500">{formatDateTime(item.completedAt)}</p>
                      {item.referenceCode && <p className="text-xs text-slate-500">Mã: {item.referenceCode}</p>}
                    </div>
                  )}
                </td>
                <td className="px-4 py-3 text-right">
                  {item.status === "PENDING" && (
                    <Button size="small" variant="contained" onClick={() => { setTarget(item); setReference(""); }} sx={{ textTransform: "none", borderRadius: "8px" }}>
                      Đánh dấu đã hoàn
                    </Button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <Dialog open={Boolean(target)} onClose={() => !busy && setTarget(null)} fullWidth maxWidth="xs">
        <DialogTitle>Xác nhận đã hoàn tiền</DialogTitle>
        <DialogContent>
          {target && (
            <div className="space-y-3 pt-1 text-sm text-slate-700">
              <p>
                Đơn <b>{target.bookingCode}</b>: MeGo chuyển <b>{formatVnd(target.refundAmount)}</b> cho {target.customerName || "khách"} qua{" "}
                {target.paymentMethod || "phương thức thanh toán ban đầu"}.
              </p>
              <TextField
                autoFocus
                fullWidth
                size="small"
                label="Mã tham chiếu giao dịch hoàn tiền"
                value={reference}
                onChange={(e) => setReference(e.target.value)}
                slotProps={{ htmlInput: { maxLength: 100 } }}
              />
              <p className="text-xs text-slate-500">Khách sẽ nhận thông báo kèm mã tham chiếu này. Không thể hoàn tác.</p>
            </div>
          )}
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setTarget(null)} disabled={busy} sx={{ textTransform: "none" }}>Hủy</Button>
          <Button variant="contained" onClick={() => void submit()} disabled={busy} sx={{ textTransform: "none" }}>
            {busy ? "Đang lưu..." : "Xác nhận đã hoàn"}
          </Button>
        </DialogActions>
      </Dialog>
    </div>
  );
}
