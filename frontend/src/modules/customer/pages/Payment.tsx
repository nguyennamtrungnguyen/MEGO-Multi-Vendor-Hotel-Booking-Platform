import { useCallback, useEffect, useRef, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { Button, CircularProgress, TextField } from "@mui/material";
import ContentCopyIcon from "@mui/icons-material/ContentCopy";
import CheckCircleIcon from "@mui/icons-material/CheckCircle";
import CancelOutlinedIcon from "@mui/icons-material/CancelOutlined";
import ReportProblemOutlinedIcon from "@mui/icons-material/ReportProblemOutlined";
import { toast } from "react-toastify";
import { customerApiMethods } from "../services/customerApi";
import {
  claimTransfer,
  getCustomerV2UnreadCount,
  getPaymentInfo,
  getPaymentState,
  PaymentFlowApiError,
  submitPaymentReport,
  type PaymentInfoDto,
  type PaymentStateDto,
} from "../services/paymentFlowApi";
import type { CustomerBooking } from "../types/customer.types";
import { useEffect, useMemo, useRef, useState, type ChangeEvent } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { Button, CircularProgress } from "@mui/material";
import CheckIcon from "@mui/icons-material/Check";
import AddPhotoAlternateOutlined from "@mui/icons-material/AddPhotoAlternateOutlined";
import { customerApiMethods, validateProofImage } from "../services/customerApi";
import type { CustomerBooking, CustomerData } from "../types/customer.types";
import type { RoomSelection } from "../types/customer.types";
import BookingSummary from "../components/BookingSummary";
import BookingHoldTimer from "../components/BookingHoldTimer";
import { useBookingHold } from "../components/useBookingHold";
import { usePolling } from "../hooks/usePolling";
import { formatVnd } from "../utils/formatters";

export default function Payment() {
  const { bookingId } = useParams();
  const navigate = useNavigate();

  const [booking, setBooking] = useState<CustomerBooking | null>(null);
  const [paymentInfo, setPaymentInfo] = useState<PaymentInfoDto | null>(null);
  const [paymentState, setPaymentState] = useState<PaymentStateDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [qrFailed, setQrFailed] = useState(false);

  // Report modal/form state
  const [showReportForm, setShowReportForm] = useState(false);
  const [reportDesc, setReportDesc] = useState("");
  const [receiptFile, setReceiptFile] = useState<File | null>(null);
  const [reportBusy, setReportBusy] = useState(false);

  const prevUnreadRef = useRef<number | null>(null);

  const loadAll = useCallback(async () => {
    if (!bookingId) return;
    const [b, info, state] = await Promise.all([
      customerApiMethods.getBooking(bookingId),
      getPaymentInfo(bookingId),
      getPaymentState(bookingId),
    ]);
    if (b) setBooking(b);
    setPaymentInfo(info);
    setPaymentState(state);
    setQrFailed(false);
  }, [bookingId]);

  const [proofFile, setProofFile] = useState<File | null>(null);
  const proofInputRef = useRef<HTMLInputElement>(null);
  const proofPreview = useMemo(() => (proofFile ? URL.createObjectURL(proofFile) : null), [proofFile]);
  useEffect(() => () => {
    if (proofPreview) URL.revokeObjectURL(proofPreview);
  }, [proofPreview]);
  const pickProof = (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) return;
    const problem = validateProofImage(file);
    if (problem) {
      setError(problem);
      return;
    }
    setError("");
    setProofFile(file);
  };
  const { expired } = useBookingHold(booking?.holdUntil ?? null);
  useEffect(() => {
    if (!bookingId) return;
    let active = true;
    void Promise.all([
      customerApiMethods.getBooking(bookingId),
      getPaymentInfo(bookingId),
      getPaymentState(bookingId),
    ])
      .then(([b, info, state]) => {
        if (!active) return;
        if (b) setBooking(b);
        setPaymentInfo(info);
        setPaymentState(state);
        setQrFailed(false);
      })
      .catch((err) => {
        if (active) {
          setError(err instanceof Error ? err.message : "Không thể tải thông tin thanh toán.");
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [bookingId]);

  const currentStatus = paymentState?.status ?? paymentInfo?.status ?? booking?.status;
  const shouldPollState =
    Boolean(bookingId) &&
    (currentStatus === "PENDING_PAYMENT" ||
      currentStatus === "AWAITING_PARTNER_CONFIRM" ||
      currentStatus === "PAYMENT_DISPUTED");

  // Polling trạng thái đơn mỗi 4 giây (tạm dừng khi tab ẩn)
  usePolling(
    async () => {
      if (!bookingId) return;
      try {
        const nextState = await getPaymentState(bookingId);
        setPaymentState((prev) => {
          if (prev && prev.status !== nextState.status) {
            if (nextState.status === "CONFIRMED") {
              toast.success("Đặt phòng thành công! Khách sạn đã xác nhận thanh toán.");
            } else if (nextState.status === "REJECTED") {
              toast.error("Khách sạn chưa xác nhận được khoản chuyển khoản.");
            } else if (nextState.status === "CANCELLED") {
              toast.warning(nextState.cancelReason || "Đơn đặt phòng đã bị hủy.");
            }
          }
          return nextState;
        });
      } catch {
        // Bỏ qua lỗi mạng thoáng qua khi polling
      }
    },
    4000,
    shouldPollState
  );

  // Polling thông báo chưa đọc mỗi 20 giây
  usePolling(
    async () => {
      try {
        const count = await getCustomerV2UnreadCount();
        if (prevUnreadRef.current !== null && count > prevUnreadRef.current) {
          toast.info("Bạn có thông báo mới về đơn đặt phòng.");
        }
        prevUnreadRef.current = count;
      } catch {
        // Ignore transient polling error
      }
    },
    20000,
    Boolean(bookingId)
  );

  const holdTarget =
    currentStatus === "AWAITING_PARTNER_CONFIRM"
      ? paymentState?.partnerRespondBy ?? null
      : paymentState?.holdExpiresAt ?? paymentInfo?.holdExpiresAt ?? booking?.holdUntil ?? null;
  const serverTime = paymentState?.serverTime ?? paymentInfo?.serverTime ?? null;
  const { expired } = useBookingHold(holdTarget, serverTime);

  const copyText = async (label: string, text: string) => {
    try {
      await navigator.clipboard.writeText(text);
      toast.success(`Đã sao chép ${label}`);
    } catch {
      toast.info(`${label}: ${text}`);
    }
  };

  const handleClaimTransfer = async () => {
    if (!bookingId || busy) return;
    setBusy(true);
    setError("");
    try {
      const nextState = await claimTransfer(bookingId);
      setPaymentState(nextState);
      toast.success("Đã gửi thông báo chuyển khoản tới khách sạn.");
    } catch (err) {
      if (err instanceof PaymentFlowApiError && err.status === 409) {
        await loadAll().catch(() => undefined);
      }
      setError(err instanceof Error ? err.message : "Không thể gửi xác nhận chuyển khoản.");
      if (success) {
        // Ảnh giao dịch không bắt buộc: có thì tải lên cùng lúc, không thì thêm sau ở chi tiết đơn
        const proofUrl = proofFile ? await customerApiMethods.uploadProofImage(proofFile) : undefined;
        await customerApiMethods.confirmPayment(booking.id, method, proofUrl);
      }
      navigate(
        `/customer/payment-result?status=${success ? "success" : "failed"}&bookingCode=${encodeURIComponent(booking.bookingCode)}&bookingId=${encodeURIComponent(booking.id)}&vnp_ResponseCode=${success ? "00" : "24"}`,
        { replace: true },
      );
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : "Không thể xử lý thanh toán.",
      );
    } finally {
      setBusy(false);
    }
  };

  const handleSubmitReport = async () => {
    if (!bookingId || reportBusy) return;
    setReportBusy(true);
    setError("");
    try {
      await submitPaymentReport(bookingId, reportDesc, receiptFile);
      toast.success("Đã gửi khiếu nại lên quản trị viên.");
      setShowReportForm(false);
      setReportDesc("");
      setReceiptFile(null);
      await loadAll();
    } catch (err) {
      if (err instanceof PaymentFlowApiError && err.status === 409) {
        await loadAll().catch(() => undefined);
      }
      setError(err instanceof Error ? err.message : "Không thể gửi khiếu nại.");
    } finally {
      setReportBusy(false);
    }
  };

  if (!bookingId) {
    return (
      <main className="mx-auto max-w-3xl px-4 py-16 text-center">
        <section className="rounded-2xl bg-white p-8 shadow-sm">
          <h1 className="text-xl font-bold text-slate-900">Thiếu mã đơn đặt phòng</h1>
          <Link className="mt-4 inline-block font-semibold text-blue-600" to="/customer/mybookings">
            Về danh sách đặt phòng
          </Link>
        </section>
      </main>
    );
  }

  if (loading) {
    return (
      <div className="flex min-h-96 items-center justify-center">
        <CircularProgress aria-label="Đang tải thông tin thanh toán" />
      </div>
    );
  }

  if (!booking || !paymentInfo) {
    return (
      <main className="mx-auto max-w-3xl px-4 py-16 text-center">
        <section className="rounded-2xl bg-white p-8 shadow-sm">
          <h1 className="text-xl font-bold text-slate-900">Không tìm thấy thông tin thanh toán</h1>
          <p className="mt-2 text-sm text-slate-600">{error || "Đơn đặt phòng không tồn tại."}</p>
          <Link className="mt-4 inline-block font-semibold text-blue-600" to="/customer/mybookings">
            Về danh sách đặt phòng
          </Link>
        </section>
      </main>
    );
  }

  return (
    <div className="min-h-screen bg-[#f7f8fd] text-[#17233c]">
      <main className="mx-auto w-full max-w-6xl px-4 py-6">
        <div className="mb-5 flex flex-wrap items-center justify-between gap-3">
          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-blue-600">
              Mã đơn: {paymentInfo.bookingCode}
            </p>
            <h1 className="text-2xl font-bold">Thanh toán chuyển khoản ngân hàng</h1>
          </div>
          {currentStatus === "PENDING_PAYMENT" && (
            <BookingHoldTimer
              holdUntil={holdTarget}
              serverTime={serverTime}
              variant="payment"
              label="Thời gian giữ phòng còn lại"
            />
          )}
          {currentStatus === "AWAITING_PARTNER_CONFIRM" && (
            <BookingHoldTimer
              holdUntil={holdTarget}
              serverTime={serverTime}
              variant="payment"
              label="Thời gian chờ khách sạn phản hồi"
            />
          )}
        </div>

        {error && (
          <div className="mb-4 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700">
            {error}
          </div>
        )}

        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          <section className="space-y-5 lg:col-span-7">
            {/* Trạng thái CONFIRMED */}
            {currentStatus === "CONFIRMED" && (
              <div className="rounded-2xl border border-emerald-200 bg-emerald-50 p-6">
                <div className="flex items-center gap-3 text-emerald-700">
                  <CheckCircleIcon fontSize="large" />
                  <div>
                    <h2 className="text-lg font-bold">Đặt phòng thành công!</h2>
                    <p className="text-sm">
                      Khách sạn đã xác nhận khoản thanh toán {formatVnd(paymentInfo.amount)}.
                    </p>
                  </div>
                </div>
                <div className="mt-5 flex flex-wrap gap-3">
                  <Button
                    variant="contained"
                    onClick={() => navigate(`/customer/bookings/${booking.id}`)}
                  >
                    Xem chi tiết đơn
                  </Button>
                  <Button variant="outlined" onClick={() => navigate("/customer/mybookings")}>
                    Đơn đặt phòng của tôi
                  </Button>
                </div>
              </div>
              )}
              <PaymentOption
                selected={method === "Thanh toán tại khách sạn"}
                onChange={() => setMethod("Thanh toán tại khách sạn")}
                title="Thanh toán tại khách sạn khi nhận phòng"
                badge={canPayAtHotel ? "Không cần trả trước" : "Không khả dụng"}
                meta="Thanh toán trực tiếp tại quầy lễ tân"
                disabled={!canPayAtHotel}
              />
            </div>
            {method !== "Thanh toán tại khách sạn" && (
              <div className="mt-4 rounded-lg border border-dashed border-[#bcd0ff] bg-white p-4 text-sm shadow-sm">
                <p className="font-semibold text-[#17233c]">Ảnh giao dịch <span className="font-normal text-slate-500">(không bắt buộc)</span></p>
                <p className="mt-1 text-xs text-slate-500">
                  Khách sạn sẽ kiểm tra giao dịch rồi xác nhận đơn. Bạn có thể tải ảnh chuyển khoản / biên lai ngay bây giờ
                  hoặc bổ sung sau trong chi tiết đơn.
                </p>
                <input ref={proofInputRef} type="file" accept="image/*" className="hidden" onChange={pickProof} />
                {proofFile && proofPreview ? (
                  <div className="mt-3 flex items-center gap-3">
                    <img src={proofPreview} alt="Ảnh giao dịch đã chọn" className="h-16 w-16 rounded-lg border object-cover" />
                    <span className="min-w-0 flex-1 truncate text-xs text-slate-600">{proofFile.name}</span>
                    <Button size="small" color="error" onClick={() => setProofFile(null)} sx={{ textTransform: "none" }}>
                      Bỏ ảnh
                    </Button>
                  </div>
                ) : (
                  <Button
                    size="small"
                    variant="outlined"
                    startIcon={<AddPhotoAlternateOutlined />}
                    onClick={() => proofInputRef.current?.click()}
                    sx={{ mt: 2, borderRadius: "8px", textTransform: "none", fontWeight: 600 }}
                  >
                    Chọn ảnh giao dịch
                  </Button>
                )}
              </div>
            )}
            {error && (
              <p
                role="alert"
                className="mt-4 rounded-lg bg-red-50 p-3 text-sm text-red-700"
              >
                {error}
              </p>
            )}

            {/* Trạng thái REJECTED */}
            {currentStatus === "REJECTED" && (
              <div className="rounded-2xl border border-red-200 bg-red-50 p-6">
                <div className="flex items-center gap-3 text-red-700">
                  <CancelOutlinedIcon fontSize="large" />
                  <div>
                    <h2 className="text-lg font-bold">Thanh toán chưa được xác nhận</h2>
                    <p className="text-sm">
                      Lý do: {paymentState?.rejectedReason || "Khách sạn chưa nhận được tiền."}
                    </p>
                  </div>
                </div>
                <div className="mt-4">
                  <Button variant="outlined" onClick={() => navigate("/hotels")}>
                    Đặt phòng khác
                  </Button>
                </div>
              </div>
            )}
            <div className="mt-4 flex flex-wrap items-center gap-3">
              <Button
                disabled={busy || expired || paymentDisabled}
                onClick={() => void settle(true)}
                variant="contained"
                sx={{
                  borderRadius: 2,
                  bgcolor: "#1677ff",
                  textTransform: "none",
                  fontWeight: 700,
                }}
              >
                {busy ? "Đang xử lý…" : "Thanh toán ngay"}
              </Button>
              {method === "VNPay" && (
                <Button
                  disabled={busy || expired}
                  color="error"
                  onClick={() => void settle(false)}
                >
                  Mô phỏng thất bại
                </Button>
              )}
            </div>
          </section>
          <BookingSummary
            room={{
              hotelId: booking.hotelId,
              hotelName: booking.hotelName,
              hotelAddress: booking.hotelAddress,
              hotelImageUrl: booking.hotelImageUrl,
              roomTypeId: booking.roomName,
              roomName: booking.roomName,
              pricePerNight: booking.pricePerNight,
              availableRooms: booking.numberOfRooms,
              freeCancellation: booking.cancellationPolicy.includes("Miễn phí"),
              payAtHotel: booking.payAtHotel,
            } satisfies RoomSelection}
            checkIn={booking.checkIn}
            checkOut={booking.checkOut}
            numberOfNights={booking.numberOfNights}
            numberOfRooms={booking.numberOfRooms}
            numberOfGuests={booking.numberOfGuests}
            roomTotal={booking.subtotal ?? booking.pricePerNight * booking.numberOfNights * booking.numberOfRooms}
            vat={booking.taxes}
            promotionDiscount={booking.promotionDiscount ?? 0}
            pointsDiscount={booking.pointsDiscount ?? 0}
            total={booking.total}
            agreed
            onAgreeChange={() => undefined}
            formError=""
            onContinue={() => undefined}
            isExpired={expired}
            isSaving={false}
            readOnly
          />
        </div>
      </div>
    </main>
  );
}

            {/* Trạng thái CANCELLED */}
            {currentStatus === "CANCELLED" && (
              <div className="rounded-2xl border border-amber-200 bg-amber-50 p-6">
                <h2 className="text-lg font-bold text-amber-800">Đơn đặt phòng đã hủy</h2>
                <p className="mt-1 text-sm text-amber-700">
                  {paymentState?.cancelReason || "Đơn đã hết hạn giữ chỗ hoặc đã được hủy."}
                </p>
                <div className="mt-4">
                  <Button variant="outlined" onClick={() => navigate("/customer/mybookings")}>
                    Về đơn đặt phòng của tôi
                  </Button>
                </div>
              </div>
            )}

            {/* Trạng thái PAYMENT_DISPUTED */}
            {currentStatus === "PAYMENT_DISPUTED" && (
              <div className="rounded-2xl border border-blue-200 bg-blue-50 p-6">
                <h2 className="text-lg font-bold text-blue-800">
                  Đang chờ quản trị viên xử lý khiếu nại
                </h2>
                <p className="mt-1 text-sm text-blue-700">
                  Khiếu nại của bạn đã được ghi nhận. Quản trị viên sẽ kiểm tra sao kê và phản hồi
                  sớm nhất.
                </p>
              </div>
            )}

            {/* Trạng thái AWAITING_PARTNER_CONFIRM */}
            {currentStatus === "AWAITING_PARTNER_CONFIRM" && (
              <div className="rounded-2xl border border-blue-200 bg-white p-6 shadow-sm">
                <div className="flex items-center gap-3">
                  <CircularProgress size={22} />
                  <div>
                    <h2 className="text-lg font-bold text-slate-900">
                      Đang chờ khách sạn xác nhận thanh toán...
                    </h2>
                    <p className="text-sm text-slate-600">
                      Hệ thống tự động kiểm tra trạng thái mỗi vài giây. Bạn có thể F5 hoặc mở lại
                      trang này bất kỳ lúc nào.
                    </p>
                  </div>
                </div>

                {paymentState?.canReport && !showReportForm && (
                  <div className="mt-5 rounded-xl border border-amber-200 bg-amber-50 p-4">
                    <div className="flex items-start gap-2 text-amber-800">
                      <ReportProblemOutlinedIcon fontSize="small" />
                      <div className="text-sm">
                        <p className="font-semibold">Khách sạn đã quá thời hạn phản hồi</p>
                        <p className="mt-0.5">
                          Nếu bạn đã chuyển khoản thành công nhưng chưa được xác nhận, hãy gửi khiếu
                          nại kèm ảnh biên lai cho Admin.
                        </p>
                      </div>
                    </div>
                    <Button
                      className="mt-3"
                      variant="contained"
                      color="warning"
                      size="small"
                      onClick={() => setShowReportForm(true)}
                    >
                      Báo cáo cho admin
                    </Button>
                  </div>
                )}

                {showReportForm && (
                  <div className="mt-5 space-y-3 rounded-xl border border-slate-200 bg-slate-50 p-4">
                    <h3 className="font-semibold text-slate-900">Gửi khiếu nại thanh toán</h3>
                    <TextField
                      fullWidth
                      multiline
                      minRows={3}
                      label="Mô tả giao dịch chuyển khoản"
                      placeholder="Ví dụ: Đã chuyển 1.600.000đ lúc 14:05 qua Vietcombank..."
                      value={reportDesc}
                      onChange={(e) => setReportDesc(e.target.value)}
                    />
                    <div>
                      <label className="block text-xs font-medium text-slate-600">
                        Ảnh biên lai (PNG, JPG, WEBP — tối đa 2MB)
                      </label>
                      <input
                        type="file"
                        accept="image/png,image/jpeg,image/webp"
                        className="mt-1 text-sm"
                        onChange={(e) => setReceiptFile(e.target.files?.[0] ?? null)}
                      />
                    </div>
                    <div className="flex gap-2">
                      <Button
                        variant="contained"
                        disabled={reportBusy || !reportDesc.trim()}
                        onClick={() => void handleSubmitReport()}
                      >
                        {reportBusy ? "Đang gửi..." : "Gửi khiếu nại"}
                      </Button>
                      <Button
                        variant="text"
                        onClick={() => {
                          setShowReportForm(false);
                          setReceiptFile(null);
                        }}
                      >
                        Đóng
                      </Button>
                    </div>
                  </div>
                )}
              </div>
            )}

            {/* Trạng thái PENDING_PAYMENT: Hiển thị QR & thông tin chuyển khoản */}
            {currentStatus === "PENDING_PAYMENT" && (
              <div className="rounded-2xl bg-white p-6 shadow-sm">
                <h2 className="text-lg font-bold">Quét mã QR để chuyển khoản</h2>
                <p className="mt-1 text-sm text-slate-600">
                  Vui lòng chuyển đúng số tiền và nội dung chuyển khoản bên dưới trước khi hết giờ.
                </p>

                <div className="mt-5 grid grid-cols-1 gap-6 sm:grid-cols-2">
                  <div className="flex flex-col items-center justify-center rounded-xl border border-slate-200 bg-slate-50 p-4">
                    {!qrFailed && paymentInfo.qrUrl ? (
                      <img
                        src={paymentInfo.qrUrl}
                        alt="Mã QR chuyển khoản VietQR"
                        className="max-h-64 w-auto rounded-lg"
                        onError={() => setQrFailed(true)}
                      />
                    ) : (
                      <div className="text-center text-sm text-slate-600">
                        <p className="font-semibold text-slate-800">
                          Không tải được ảnh QR. Vui lòng chuyển khoản thủ công theo thông tin bên
                          cạnh.
                        </p>
                      </div>
                    )}
                  </div>

                  <div className="space-y-3 text-sm">
                    <div>
                      <span className="text-xs text-slate-500">Ngân hàng</span>
                      <p className="font-semibold">{paymentInfo.bankName}</p>
                    </div>
                    <div>
                      <span className="text-xs text-slate-500">Số tài khoản</span>
                      <div className="flex items-center gap-2">
                        <p className="font-mono text-base font-bold">{paymentInfo.accountNo}</p>
                        <button
                          type="button"
                          onClick={() => void copyText("số tài khoản", paymentInfo.accountNo)}
                          className="text-blue-600 hover:text-blue-800"
                          aria-label="Sao chép số tài khoản"
                        >
                          <ContentCopyIcon fontSize="small" />
                        </button>
                      </div>
                    </div>
                    <div>
                      <span className="text-xs text-slate-500">Chủ tài khoản</span>
                      <p className="font-semibold">{paymentInfo.accountName}</p>
                    </div>
                    <div>
                      <span className="text-xs text-slate-500">Số tiền</span>
                      <p className="text-lg font-bold text-blue-600">
                        {formatVnd(paymentInfo.amount)}
                      </p>
                    </div>
                    <div>
                      <span className="text-xs text-slate-500">Nội dung chuyển khoản</span>
                      <div className="flex items-center gap-2">
                        <p className="font-mono font-bold text-slate-900">
                          {paymentInfo.transferContent}
                        </p>
                        <button
                          type="button"
                          onClick={() =>
                            void copyText("nội dung chuyển khoản", paymentInfo.transferContent)
                          }
                          className="text-blue-600 hover:text-blue-800"
                          aria-label="Sao chép nội dung chuyển khoản"
                        >
                          <ContentCopyIcon fontSize="small" />
                        </button>
                      </div>
                    </div>
                  </div>
                </div>

                <div className="mt-6 flex flex-wrap gap-3">
                  <Button
                    variant="contained"
                    size="large"
                    disabled={busy || expired}
                    onClick={() => void handleClaimTransfer()}
                  >
                    {busy ? "Đang gửi..." : "Tôi đã chuyển tiền"}
                  </Button>
                  <Button
                    variant="outlined"
                    color="inherit"
                    onClick={() => navigate("/customer/mybookings")}
                  >
                    Thanh toán sau
                  </Button>
                </div>
              </div>
            )}
          </section>

          <aside className="lg:col-span-5">
            <BookingSummary
              room={{
                hotelId: booking.hotelId,
                hotelName: booking.hotelName,
                hotelAddress: booking.hotelAddress,
                hotelImageUrl: booking.hotelImageUrl ?? "",
                roomTypeId: "",
                roomName: booking.roomName,
                pricePerNight: booking.pricePerNight,
                availableRooms: 1,
                freeCancellation: true,
                payAtHotel: false,
              }}
              checkIn={booking.checkIn}
              checkOut={booking.checkOut}
              numberOfNights={booking.numberOfNights}
              numberOfRooms={booking.numberOfRooms}
              numberOfGuests={booking.numberOfGuests}
              roomTotal={booking.pricePerNight * booking.numberOfNights * booking.numberOfRooms}
              vat={booking.taxes}
              promotionDiscount={booking.discount}
              pointsDiscount={0}
              total={paymentInfo.amount}
              agreed={true}
              onAgreeChange={() => undefined}
              formError=""
              onContinue={() => undefined}
              isExpired={expired}
              isSaving={busy}
              readOnly
            />
          </aside>
        </div>
      </main>
    </div>
  );
}
