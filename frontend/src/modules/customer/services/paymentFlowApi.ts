import axios from "axios";
import apiClient, { getApiErrorMessage } from "../../../services/apiClient";

export type PaymentFlowBookingStatus =
  | "PENDING_PAYMENT"
  | "AWAITING_PARTNER_CONFIRM"
  | "CONFIRMED"
  | "REJECTED"
  | "PAYMENT_DISPUTED"
  | "CANCELLED"
  | "CHECKED_IN"
  | "COMPLETED"
  | "NO_SHOW";

export type PaymentRequestStatus = "PENDING" | "CONFIRMED" | "REJECTED" | "EXPIRED";
export type PaymentReportStatus = "OPEN" | "IN_PROGRESS" | "RESOLVED";
export type PaymentReportResolution = "CONFIRM_BOOKING" | "CANCEL_AND_REFUND";

export interface BookingFlowDto {
  id: number;
  bookingCode: string;
  status: PaymentFlowBookingStatus;
  paymentStatus: string;
  paymentMethod: string;
  hotelId: string;
  hotelName: string;
  hotelAddress: string;
  hotelImageUrl?: string | null;
  roomTypeId: string;
  roomName: string;
  checkIn: string;
  checkOut: string;
  nights: number;
  rooms: number;
  adults: number;
  children: number;
  roomPrice: number;
  taxAmount: number;
  discountAmount: number;
  totalAmount: number;
  promoCode?: string | null;
  cancellationPolicy?: string | null;
  holdExpiresAt?: string | null;
  claimedAt?: string | null;
  partnerRespondBy?: string | null;
  confirmedAt?: string | null;
  rejectedReason?: string | null;
  cancelReason?: string | null;
  refundAmount?: number | null;
  createdAt?: string | null;
  serverTime?: string | null;
}

export interface CreateBankTransferBookingRequest {
  hotelId: number | string;
  roomTypeId: number | string;
  checkIn: string;
  checkOut: string;
  rooms: number;
  adults: number;
  children: number;
  guestName: string;
  guestPhone: string;
  guestEmail?: string;
  specialRequest?: string;
  expectedArrival?: string;
  promoCode?: string;
  useMeGoPoints?: boolean;
  subtotal?: number;
  taxes?: number;
  discount?: number;
  total?: number;
}

export interface PaymentInfoDto {
  bookingId: number;
  bookingCode: string;
  status: PaymentFlowBookingStatus;
  paymentStatus: string;
  amount: number;
  transferContent: string;
  holdExpiresAt?: string | null;
  serverTime?: string | null;
  bankCode: string;
  bankName: string;
  accountNo: string;
  accountName: string;
  qrImageUrl?: string | null;
  qrUrl: string;
}

export interface PaymentStateDto {
  bookingId: number;
  bookingCode: string;
  status: PaymentFlowBookingStatus;
  paymentStatus: string;
  holdExpiresAt?: string | null;
  claimedAt?: string | null;
  partnerRespondBy?: string | null;
  confirmedAt?: string | null;
  rejectedReason?: string | null;
  cancelReason?: string | null;
  canReport: boolean;
  hasOpenReport: boolean;
  latestReportId?: number | null;
  serverTime?: string | null;
}

export interface PromoValidateRequest {
  code: string;
  hotelId: number | string;
  roomTypeId?: number | string;
  checkIn: string;
  checkOut: string;
  rooms: number;
}

export interface PromoValidateResponse {
  valid: boolean;
  code: string;
  name?: string | null;
  originalAmount: number;
  discountAmount: number;
  finalAmount: number;
  message: string;
}

export interface HotelPaymentAccountDto {
  hotelId?: number;
  bankCode: string;
  bankName: string;
  accountNo: string;
  accountName: string;
  qrImageUrl?: string | null;
  updatedAt?: string | null;
}

export interface PaymentRequestDto {
  id: number;
  bookingId: number;
  bookingCode: string;
  hotelId: number;
  hotelName?: string | null;
  guestName?: string | null;
  guestPhone?: string | null;
  roomName?: string | null;
  checkIn?: string | null;
  checkOut?: string | null;
  amount: number;
  transferContent: string;
  status: PaymentRequestStatus;
  createdAt?: string | null;
  respondBy?: string | null;
  respondedAt?: string | null;
  rejectReason?: string | null;
  respondedBy?: number | null;
}

export interface PaymentReportNoteDto {
  id: number;
  reportId: number;
  adminId: number;
  adminName?: string | null;
  note: string;
  createdAt?: string | null;
}

export interface PaymentReportDto {
  id: number;
  bookingId: number;
  bookingCode?: string | null;
  hotelId: number;
  hotelName?: string | null;
  customerId: number;
  customerName?: string | null;
  customerEmail?: string | null;
  customerPhone?: string | null;
  bookingStatus?: PaymentFlowBookingStatus | null;
  paymentStatus?: string | null;
  amount: number;
  description: string;
  evidenceUrl?: string | null;
  status: PaymentReportStatus;
  resolution?: PaymentReportResolution | null;
  conclusion?: string | null;
  createdAt?: string | null;
  resolvedAt?: string | null;
  resolvedBy?: number | null;
  notes?: PaymentReportNoteDto[];
}

export interface UnifiedNotificationDto {
  id: number;
  role: "CUSTOMER" | "PARTNER" | "ADMIN";
  targetId: number;
  type: string;
  title: string;
  body: string;
  bookingId?: number | null;
  read: boolean;
  createdAt?: string | null;
}

export class PaymentFlowApiError extends Error {
  status?: number;
  latestStatus?: string;

  constructor(message: string, status?: number, latestStatus?: string) {
    super(message);
    this.name = "PaymentFlowApiError";
    this.status = status;
    this.latestStatus = latestStatus;
  }
}

const mapError = (error: unknown): never => {
  if (axios.isAxiosError<{ message?: string; latestStatus?: string }>(error)) {
    const status = error.response?.status;
    const latestStatus = error.response?.data?.latestStatus;
    const serverMsg = error.response?.data?.message;

    if (status === 400) {
      throw new PaymentFlowApiError(
        serverMsg || getApiErrorMessage(error, "Dữ liệu yêu cầu không hợp lệ."),
        status
      );
    }
    if (status === 401) {
      throw new PaymentFlowApiError(
        serverMsg || "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.",
        status
      );
    }
    if (status === 403) {
      throw new PaymentFlowApiError(
        serverMsg || "Bạn không có quyền thực hiện thao tác này.",
        status
      );
    }
    if (status === 404) {
      throw new PaymentFlowApiError(
        serverMsg || "Không tìm thấy dữ liệu hoặc đơn đặt phòng.",
        status
      );
    }
    if (status === 409) {
      throw new PaymentFlowApiError(
        serverMsg || "Trạng thái đơn đã thay đổi, hệ thống sẽ tải lại trạng thái mới nhất.",
        status,
        latestStatus
      );
    }
    throw new PaymentFlowApiError(getApiErrorMessage(error), status, latestStatus);
  }
  throw new PaymentFlowApiError(getApiErrorMessage(error));
};

// ── Customer APIs ─────────────────────────────────────────────────────────────

export const validatePromo = async (
  payload: PromoValidateRequest
): Promise<PromoValidateResponse> => {
  try {
    const res = await apiClient.post<PromoValidateResponse>("/customer/promo/validate", payload);
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const createBankTransferBooking = async (
  payload: CreateBankTransferBookingRequest
): Promise<BookingFlowDto> => {
  try {
    const res = await apiClient.post<BookingFlowDto>("/customer/bookings/bank-transfer", payload);
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const getPaymentInfo = async (bookingId: number | string): Promise<PaymentInfoDto> => {
  try {
    const res = await apiClient.get<PaymentInfoDto>(
      `/customer/bookings/${encodeURIComponent(String(bookingId))}/payment-info`
    );
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const getPaymentState = async (bookingId: number | string): Promise<PaymentStateDto> => {
  try {
    const res = await apiClient.get<PaymentStateDto>(
      `/customer/bookings/${encodeURIComponent(String(bookingId))}/payment-state`
    );
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const claimTransfer = async (bookingId: number | string): Promise<PaymentStateDto> => {
  try {
    const res = await apiClient.post<PaymentStateDto>(
      `/customer/bookings/${encodeURIComponent(String(bookingId))}/claim-transfer`
    );
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

const ALLOWED_RECEIPT_TYPES = ["image/png", "image/jpeg", "image/webp"];
const MAX_RECEIPT_BYTES = 2 * 1024 * 1024;

export const submitPaymentReport = async (
  bookingId: number | string,
  description: string,
  receiptFile?: File | null
): Promise<PaymentReportDto> => {
  if (!description.trim()) {
    throw new PaymentFlowApiError("Vui lòng nhập mô tả khiếu nại.", 400);
  }
  if (receiptFile) {
    if (!ALLOWED_RECEIPT_TYPES.includes(receiptFile.type)) {
      throw new PaymentFlowApiError("Chỉ chấp nhận ảnh biên lai định dạng PNG, JPG hoặc WEBP.", 400);
    }
    if (receiptFile.size > MAX_RECEIPT_BYTES) {
      throw new PaymentFlowApiError("Ảnh biên lai không được vượt quá 2MB.", 400);
    }
  }

  const formData = new FormData();
  formData.append("description", description.trim());
  if (receiptFile) {
    formData.append("receipt", receiptFile);
  }

  try {
    const res = await apiClient.post<PaymentReportDto>(
      `/customer/bookings/${encodeURIComponent(String(bookingId))}/payment-report`,
      formData,
      { headers: { "Content-Type": "multipart/form-data" } }
    );
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const cancelBookingFlow = async (
  bookingId: number | string,
  reason?: string
): Promise<BookingFlowDto> => {
  try {
    const res = await apiClient.post<BookingFlowDto>(
      `/customer/bookings/${encodeURIComponent(String(bookingId))}/cancel-flow`,
      reason ? { reason } : {}
    );
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const getCustomerV2Notifications = async (
  unreadOnly = false
): Promise<UnifiedNotificationDto[]> => {
  try {
    const res = await apiClient.get<UnifiedNotificationDto[]>(
      `/customer/v2/notifications?unreadOnly=${unreadOnly}`
    );
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const getCustomerV2UnreadCount = async (): Promise<number> => {
  try {
    const res = await apiClient.get<{ unreadCount: number }>(
      "/customer/v2/notifications/unread-count"
    );
    return res.data?.unreadCount ?? 0;
  } catch (e) {
    return mapError(e);
  }
};

export const markCustomerV2NotificationRead = async (
  id: number
): Promise<UnifiedNotificationDto> => {
  try {
    const res = await apiClient.post<UnifiedNotificationDto>(
      `/customer/v2/notifications/${id}/read`
    );
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const markAllCustomerV2NotificationsRead = async (): Promise<number> => {
  try {
    const res = await apiClient.post<{ updated: number }>("/customer/v2/notifications/read-all");
    return res.data?.updated ?? 0;
  } catch (e) {
    return mapError(e);
  }
};

// ── Partner APIs ──────────────────────────────────────────────────────────────

export const getHotelPaymentAccount = async (
  hotelId: number | string
): Promise<HotelPaymentAccountDto> => {
  try {
    const res = await apiClient.get<HotelPaymentAccountDto>(
      `/partner/hotels/${encodeURIComponent(String(hotelId))}/payment-account`
    );
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const upsertHotelPaymentAccount = async (
  hotelId: number | string,
  payload: HotelPaymentAccountDto
): Promise<HotelPaymentAccountDto> => {
  try {
    const res = await apiClient.put<HotelPaymentAccountDto>(
      `/partner/hotels/${encodeURIComponent(String(hotelId))}/payment-account`,
      payload
    );
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const listPartnerPaymentRequests = async (
  status?: PaymentRequestStatus
): Promise<PaymentRequestDto[]> => {
  try {
    const url = status
      ? `/partner/payment-requests?status=${encodeURIComponent(status)}`
      : "/partner/payment-requests";
    const res = await apiClient.get<PaymentRequestDto[]>(url);
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const confirmPartnerPaymentRequest = async (
  requestId: number
): Promise<PaymentRequestDto> => {
  try {
    const res = await apiClient.post<PaymentRequestDto>(
      `/partner/payment-requests/${requestId}/confirm`
    );
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const rejectPartnerPaymentRequest = async (
  requestId: number,
  reason: string
): Promise<PaymentRequestDto> => {
  try {
    const res = await apiClient.post<PaymentRequestDto>(
      `/partner/payment-requests/${requestId}/reject`,
      { reason }
    );
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const getPartnerV2UnreadCount = async (): Promise<number> => {
  try {
    const res = await apiClient.get<{ unreadCount: number }>(
      "/partner/v2/notifications/unread-count"
    );
    return res.data?.unreadCount ?? 0;
  } catch (e) {
    return mapError(e);
  }
};

// ── Admin APIs ────────────────────────────────────────────────────────────────

export const listAdminPaymentReports = async (
  status?: PaymentReportStatus,
  hotelId?: number
): Promise<PaymentReportDto[]> => {
  try {
    const params = new URLSearchParams();
    if (status) params.set("status", status);
    if (hotelId !== undefined) params.set("hotelId", String(hotelId));
    const qs = params.toString();
    const res = await apiClient.get<PaymentReportDto[]>(
      qs ? `/admin/payment-reports?${qs}` : "/admin/payment-reports"
    );
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const getAdminPaymentReportDetail = async (
  reportId: number
): Promise<PaymentReportDto> => {
  try {
    const res = await apiClient.get<PaymentReportDto>(`/admin/payment-reports/${reportId}`);
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const addAdminPaymentReportNote = async (
  reportId: number,
  note: string
): Promise<PaymentReportNoteDto> => {
  try {
    const res = await apiClient.post<PaymentReportNoteDto>(
      `/admin/payment-reports/${reportId}/notes`,
      { note }
    );
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const markAdminPaymentReportInProgress = async (
  reportId: number
): Promise<PaymentReportDto> => {
  try {
    const res = await apiClient.post<PaymentReportDto>(
      `/admin/payment-reports/${reportId}/in-progress`
    );
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const resolveAdminPaymentReport = async (
  reportId: number,
  resolution: PaymentReportResolution,
  conclusion: string
): Promise<PaymentReportDto> => {
  try {
    const res = await apiClient.post<PaymentReportDto>(
      `/admin/payment-reports/${reportId}/resolve`,
      { resolution, conclusion }
    );
    return res.data;
  } catch (e) {
    return mapError(e);
  }
};

export const getAdminUnreadCount = async (): Promise<number> => {
  try {
    const res = await apiClient.get<{ unreadCount: number }>(
      "/admin/notifications/unread-count"
    );
    return res.data?.unreadCount ?? 0;
  } catch (e) {
    return mapError(e);
  }
};
