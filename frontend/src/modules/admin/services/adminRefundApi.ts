import apiClient, { getApiErrorMessage } from "../../../services/apiClient";

export type AdminRefundStatus = "PENDING" | "DONE";

/** Một khoản MeGo phải hoàn cho khách sau khi khách sạn duyệt hủy đơn đã thanh toán. */
export interface AdminRefund {
  bookingId: number;
  bookingCode: string;
  customerName?: string | null;
  customerEmail?: string | null;
  customerPhone?: string | null;
  hotelName?: string | null;
  paymentMethod?: string | null;
  paidAmount: number;
  refundAmount: number;
  retainedAmount: number;
  status: AdminRefundStatus;
  cancellationReason?: string | null;
  hotelNote?: string | null;
  bankName?: string | null;
  accountNo?: string | null;
  accountName?: string | null;
  approvedAt?: string | null;
  completedAt?: string | null;
  referenceCode?: string | null;
}

export const listAdminRefunds = async (status: "PENDING" | "DONE" | "ALL"): Promise<AdminRefund[]> => {
  try {
    const res = await apiClient.get<AdminRefund[]>("/admin/refunds", { params: { status } });
    return res.data;
  } catch (e) {
    throw new Error(getApiErrorMessage(e, "Không tải được danh sách hoàn tiền."), { cause: e });
  }
};

/** Đánh dấu MeGo đã chuyển hoàn tiền cho khách; mã tham chiếu giao dịch bắt buộc. */
export const completeAdminRefund = async (bookingId: number, referenceCode: string): Promise<AdminRefund> => {
  try {
    const res = await apiClient.post<AdminRefund>(`/admin/refunds/${bookingId}/complete`, { referenceCode });
    return res.data;
  } catch (e) {
    throw new Error(getApiErrorMessage(e, "Không xác nhận được việc hoàn tiền."), { cause: e });
  }
};
