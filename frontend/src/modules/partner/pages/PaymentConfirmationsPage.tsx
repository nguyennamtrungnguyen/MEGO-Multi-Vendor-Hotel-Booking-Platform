import { useCallback, useEffect, useRef, useState } from "react";
import { Button, Chip, CircularProgress, MenuItem, Select, TextField } from "@mui/material";
import { toast } from "react-toastify";
import {
  confirmPartnerPaymentRequest,
  getPartnerV2UnreadCount,
  listPartnerPaymentRequests,
  PaymentFlowApiError,
  rejectPartnerPaymentRequest,
  type PaymentRequestDto,
  type PaymentRequestStatus,
} from "../../customer/services/paymentFlowApi";
import { usePolling } from "../../customer/hooks/usePolling";
import { formatVnd } from "../../customer/utils/formatters";

export default function PaymentConfirmationsPage() {
  const [items, setItems] = useState<PaymentRequestDto[]>([]);
  const [statusFilter, setStatusFilter] = useState<PaymentRequestStatus | "ALL">("PENDING");
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [rejectTarget, setRejectTarget] = useState<PaymentRequestDto | null>(null);
  const [rejectReason, setRejectReason] = useState("");
  const prevUnreadRef = useRef<number | null>(null);

  const load = useCallback(async () => {
    const data = await listPartnerPaymentRequests(
      statusFilter === "ALL" ? undefined : statusFilter
    );
    setItems(data);
  }, [statusFilter]);

  useEffect(() => {
    let active = true;
    void listPartnerPaymentRequests(statusFilter === "ALL" ? undefined : statusFilter)
      .then((data) => {
        if (active) setItems(data);
      })
      .catch((err) => {
        if (active) toast.error(err instanceof Error ? err.message : "Không thể tải danh sách.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [statusFilter]);

  // Polling danh sách yêu cầu thanh toán mỗi 8 giây
  usePolling(
    async () => {
      try {
        await load();
      } catch {
        // Ignore transient polling errors
      }
    },
    8000,
    true
  );

  // Polling thông báo mới mỗi 20 giây
  usePolling(
    async () => {
      try {
        const count = await getPartnerV2UnreadCount();
        if (prevUnreadRef.current !== null && count > prevUnreadRef.current) {
          toast.info("Có yêu cầu xác nhận thanh toán mới.");
        }
        prevUnreadRef.current = count;
      } catch {
        // Ignore
      }
    },
    20000,
    true
  );

  const handleConfirm = async (id: number) => {
    setBusyId(id);
    try {
      await confirmPartnerPaymentRequest(id);
      toast.success("Đã xác nhận thanh toán thành công.");
      await load();
    } catch (err) {
      if (err instanceof PaymentFlowApiError && err.status === 409) {
        await load();
      }
      toast.error(err instanceof Error ? err.message : "Không thể xác nhận.");
    } finally {
      setBusyId(null);
    }
  };

  const handleReject = async () => {
    if (!rejectTarget || !rejectReason.trim()) return;
    setBusyId(rejectTarget.id);
    try {
      await rejectPartnerPaymentRequest(rejectTarget.id, rejectReason.trim());
      toast.success("Đã từ chối yêu cầu thanh toán.");
      setRejectTarget(null);
      setRejectReason("");
      await load();
    } catch (err) {
      if (err instanceof PaymentFlowApiError && err.status === 409) {
        await load();
      }
      toast.error(err instanceof Error ? err.message : "Không thể từ chối.");
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div className="space-y-5 p-4 sm:p-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-slate-900">Xác nhận thanh toán chuyển khoản</h1>
          <p className="text-sm text-slate-500">
            Tự động cập nhật mỗi 8 giây khi có khách báo đã chuyển tiền.
          </p>
        </div>
        <Select
          size="small"
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value as PaymentRequestStatus | "ALL")}
        >
          <MenuItem value="PENDING">Chờ xác nhận</MenuItem>
          <MenuItem value="CONFIRMED">Đã xác nhận</MenuItem>
          <MenuItem value="REJECTED">Đã từ chối</MenuItem>
          <MenuItem value="EXPIRED">Hết hạn</MenuItem>
          <MenuItem value="ALL">Tất cả</MenuItem>
        </Select>
      </div>

      {rejectTarget && (
        <div className="rounded-xl border border-red-200 bg-red-50 p-4 space-y-3">
          <p className="text-sm font-semibold text-red-800">
            Từ chối thanh toán cho đơn {rejectTarget.bookingCode}
          </p>
          <TextField
            fullWidth
            size="small"
            label="Lý do từ chối"
            value={rejectReason}
            onChange={(e) => setRejectReason(e.target.value)}
          />
          <div className="flex gap-2">
            <Button
              variant="contained"
              color="error"
              size="small"
              disabled={!rejectReason.trim() || busyId === rejectTarget.id}
              onClick={() => void handleReject()}
            >
              Xác nhận từ chối
            </Button>
            <Button size="small" onClick={() => setRejectTarget(null)}>
              Hủy
            </Button>
          </div>
        </div>
      )}

      {loading ? (
        <div className="flex justify-center py-12">
          <CircularProgress />
        </div>
      ) : items.length === 0 ? (
        <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
          Không có yêu cầu thanh toán nào.
        </div>
      ) : (
        <div className="space-y-3">
          {items.map((item) => (
            <div
              key={item.id}
              className="flex flex-wrap items-center justify-between gap-4 rounded-xl border border-slate-200 bg-white p-4 shadow-sm"
            >
              <div className="space-y-1 text-sm">
                <div className="flex items-center gap-2">
                  <span className="font-mono font-bold text-slate-900">{item.bookingCode}</span>
                  <Chip size="small" label={item.status} />
                </div>
                <p className="text-slate-700">
                  Khách: <strong>{item.guestName || "—"}</strong> ({item.guestPhone || "—"}) •{" "}
                  {item.roomName}
                </p>
                <p className="text-xs text-slate-500">
                  {item.hotelName} • {item.checkIn} → {item.checkOut} • Nội dung CK:{" "}
                  <span className="font-mono">{item.transferContent}</span>
                </p>
              </div>

              <div className="flex items-center gap-3">
                <span className="text-base font-bold text-blue-600">{formatVnd(item.amount)}</span>
                {item.status === "PENDING" && (
                  <>
                    <Button
                      variant="contained"
                      size="small"
                      disabled={busyId === item.id}
                      onClick={() => void handleConfirm(item.id)}
                    >
                      Xác nhận đã nhận tiền
                    </Button>
                    <Button
                      variant="outlined"
                      color="error"
                      size="small"
                      disabled={busyId === item.id}
                      onClick={() => {
                        setRejectTarget(item);
                        setRejectReason("");
                      }}
                    >
                      Từ chối
                    </Button>
                  </>
                )}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
