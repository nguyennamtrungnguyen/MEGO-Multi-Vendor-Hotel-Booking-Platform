import { useCallback, useEffect, useRef, useState } from "react";
import { Button, Chip, CircularProgress, MenuItem, Select, TextField } from "@mui/material";
import { toast } from "react-toastify";
import { API_BASE_URL } from "../../../services/apiClient";
import {
  addAdminPaymentReportNote,
  getAdminPaymentReportDetail,
  getAdminUnreadCount,
  listAdminPaymentReports,
  markAdminPaymentReportInProgress,
  PaymentFlowApiError,
  resolveAdminPaymentReport,
  type PaymentReportDto,
  type PaymentReportResolution,
  type PaymentReportStatus,
} from "../../customer/services/paymentFlowApi";
import { usePolling } from "../../customer/hooks/usePolling";
import { formatVnd } from "../../customer/utils/formatters";

const backendOrigin = API_BASE_URL.replace(/\/api\/?$/, "");

export default function PaymentReportsPage() {
  const [reports, setReports] = useState<PaymentReportDto[]>([]);
  const [selected, setSelected] = useState<PaymentReportDto | null>(null);
  const [statusFilter, setStatusFilter] = useState<PaymentReportStatus | "ALL">("OPEN");
  const [loading, setLoading] = useState(true);
  const [noteText, setNoteText] = useState("");
  const [resolution, setResolution] = useState<PaymentReportResolution>("CONFIRM_BOOKING");
  const [conclusion, setConclusion] = useState("");
  const [busy, setBusy] = useState(false);
  const prevUnreadRef = useRef<number | null>(null);

  const loadList = useCallback(async () => {
    const data = await listAdminPaymentReports(
      statusFilter === "ALL" ? undefined : statusFilter
    );
    setReports(data);
  }, [statusFilter]);

  useEffect(() => {
    let active = true;
    void listAdminPaymentReports(statusFilter === "ALL" ? undefined : statusFilter)
      .then((data) => {
        if (active) setReports(data);
      })
      .catch((err) => {
        if (active) toast.error(err instanceof Error ? err.message : "Không thể tải khiếu nại.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [statusFilter]);

  // Polling danh sách khiếu nại mỗi 10 giây
  usePolling(
    async () => {
      try {
        await loadList();
      } catch {
        // Ignore transient errors
      }
    },
    10000,
    true
  );

  // Polling thông báo Admin mỗi 20 giây
  usePolling(
    async () => {
      try {
        const count = await getAdminUnreadCount();
        if (prevUnreadRef.current !== null && count > prevUnreadRef.current) {
          toast.info("Có khiếu nại thanh toán mới cần kiểm tra.");
        }
        prevUnreadRef.current = count;
      } catch {
        // Ignore
      }
    },
    20000,
    true
  );

  const openDetail = async (id: number) => {
    try {
      const detail = await getAdminPaymentReportDetail(id);
      setSelected(detail);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : "Không tải được chi tiết khiếu nại.");
    }
  };

  const handleAddNote = async () => {
    if (!selected || !noteText.trim() || busy) return;
    setBusy(true);
    try {
      await addAdminPaymentReportNote(selected.id, noteText.trim());
      setNoteText("");
      await openDetail(selected.id);
      toast.success("Đã thêm ghi chú.");
    } catch (err) {
      toast.error(err instanceof Error ? err.message : "Không thể thêm ghi chú.");
    } finally {
      setBusy(false);
    }
  };

  const handleInProgress = async () => {
    if (!selected || busy) return;
    setBusy(true);
    try {
      const updated = await markAdminPaymentReportInProgress(selected.id);
      setSelected(updated);
      await loadList();
      toast.success("Đã chuyển sang trạng thái đang xử lý.");
    } catch (err) {
      if (err instanceof PaymentFlowApiError && err.status === 409) {
        await openDetail(selected.id);
        await loadList();
      }
      toast.error(err instanceof Error ? err.message : "Không thể cập nhật trạng thái.");
    } finally {
      setBusy(false);
    }
  };

  const handleResolve = async () => {
    if (!selected || !conclusion.trim() || busy) return;
    setBusy(true);
    try {
      const updated = await resolveAdminPaymentReport(selected.id, resolution, conclusion.trim());
      setSelected(updated);
      setConclusion("");
      await loadList();
      toast.success("Đã giải quyết khiếu nại.");
    } catch (err) {
      if (err instanceof PaymentFlowApiError && err.status === 409) {
        await openDetail(selected.id);
        await loadList();
      }
      toast.error(err instanceof Error ? err.message : "Không thể giải quyết khiếu nại.");
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-5 p-4 sm:p-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-slate-900">Xử lý khiếu nại thanh toán</h1>
          <p className="text-sm text-slate-500">Tự động cập nhật danh sách mỗi 10 giây.</p>
        </div>
        <Select
          size="small"
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value as PaymentReportStatus | "ALL")}
        >
          <MenuItem value="OPEN">Mới mở</MenuItem>
          <MenuItem value="IN_PROGRESS">Đang xử lý</MenuItem>
          <MenuItem value="RESOLVED">Đã giải quyết</MenuItem>
          <MenuItem value="ALL">Tất cả</MenuItem>
        </Select>
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <div className="space-y-3 lg:col-span-6">
          {loading ? (
            <div className="flex justify-center py-12">
              <CircularProgress />
            </div>
          ) : reports.length === 0 ? (
            <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
              Không có khiếu nại nào.
            </div>
          ) : (
            reports.map((r) => (
              <div
                key={r.id}
                onClick={() => void openDetail(r.id)}
                className={`cursor-pointer rounded-xl border bg-white p-4 shadow-sm transition ${
                  selected?.id === r.id ? "border-blue-500 ring-1 ring-blue-500" : "border-slate-200"
                }`}
              >
                <div className="flex items-center justify-between">
                  <span className="font-mono font-bold text-slate-900">
                    {r.bookingCode || `#${r.bookingId}`}
                  </span>
                  <Chip size="small" label={r.status} />
                </div>
                <p className="mt-1 text-sm text-slate-700">{r.description}</p>
                <p className="mt-1 text-xs text-slate-500">
                  {r.hotelName} • {r.customerName} • {formatVnd(r.amount)}
                </p>
              </div>
            ))
          )}
        </div>

        <div className="lg:col-span-6">
          {selected ? (
            <div className="space-y-4 rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex items-center justify-between">
                <h2 className="text-lg font-bold">
                  Chi tiết khiếu nại #{selected.id} ({selected.bookingCode})
                </h2>
                <Chip size="small" label={selected.status} />
              </div>

              <div className="space-y-1 text-sm text-slate-700">
                <p>Khách hàng: {selected.customerName} ({selected.customerPhone || selected.customerEmail})</p>
                <p>Khách sạn: {selected.hotelName}</p>
                <p>Số tiền: <strong>{formatVnd(selected.amount)}</strong></p>
                <p>Mô tả: {selected.description}</p>
              </div>

              {selected.evidenceUrl && (
                <div>
                  <p className="mb-1 text-xs font-semibold text-slate-500">Ảnh biên lai đính kèm</p>
                  <img
                    src={
                      selected.evidenceUrl.startsWith("http")
                        ? selected.evidenceUrl
                        : `${backendOrigin}${selected.evidenceUrl}`
                    }
                    alt="Biên lai chuyển khoản"
                    className="max-h-64 rounded-lg border border-slate-200"
                  />
                </div>
              )}

              <div className="space-y-2 border-t pt-3">
                <p className="text-xs font-semibold uppercase text-slate-500">Ghi chú xử lý</p>
                {(selected.notes ?? []).map((n) => (
                  <div key={n.id} className="rounded-lg bg-slate-50 p-2 text-xs text-slate-700">
                    <strong>{n.adminName || "Admin"}:</strong> {n.note}
                  </div>
                ))}
                <div className="flex gap-2">
                  <TextField
                    fullWidth
                    size="small"
                    placeholder="Thêm ghi chú nội bộ..."
                    value={noteText}
                    onChange={(e) => setNoteText(e.target.value)}
                  />
                  <Button
                    variant="outlined"
                    size="small"
                    disabled={busy || !noteText.trim()}
                    onClick={() => void handleAddNote()}
                  >
                    Lưu
                  </Button>
                </div>
              </div>

              {selected.status !== "RESOLVED" && (
                <div className="space-y-3 border-t pt-3">
                  {selected.status === "OPEN" && (
                    <Button
                      variant="outlined"
                      size="small"
                      disabled={busy}
                      onClick={() => void handleInProgress()}
                    >
                      Tiếp nhận xử lý (IN_PROGRESS)
                    </Button>
                  )}

                  <div className="space-y-2 rounded-lg bg-slate-50 p-3">
                    <Select
                      fullWidth
                      size="small"
                      value={resolution}
                      onChange={(e) => setResolution(e.target.value as PaymentReportResolution)}
                    >
                      <MenuItem value="CONFIRM_BOOKING">Xác nhận đặt phòng (CONFIRM_BOOKING)</MenuItem>
                      <MenuItem value="CANCEL_AND_REFUND">Hủy đơn & hoàn tiền (CANCEL_AND_REFUND)</MenuItem>
                    </Select>
                    <TextField
                      fullWidth
                      size="small"
                      multiline
                      minRows={2}
                      label="Kết luận xử lý"
                      value={conclusion}
                      onChange={(e) => setConclusion(e.target.value)}
                    />
                    <Button
                      variant="contained"
                      size="small"
                      disabled={busy || !conclusion.trim()}
                      onClick={() => void handleResolve()}
                    >
                      Chốt kết quả xử lý
                    </Button>
                  </div>
                </div>
              )}
            </div>
          ) : (
            <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
              Chọn một khiếu nại bên trái để xem chi tiết và xử lý.
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
