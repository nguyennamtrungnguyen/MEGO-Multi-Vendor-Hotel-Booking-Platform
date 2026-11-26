import apiClient from "../../../services/apiClient";

/** Thông báo của admin (hoàn tiền cần xử lý, khiếu nại thanh toán...). */
export interface AdminNotification {
  id: number;
  type: string;
  title: string;
  body: string;
  bookingId?: number | null;
  read: boolean;
  createdAt?: string | null;
}

export const listAdminNotifications = async (): Promise<AdminNotification[]> => {
  const res = await apiClient.get<AdminNotification[]>("/admin/notifications");
  return Array.isArray(res.data) ? res.data : [];
};

export const markAdminNotificationRead = async (id: number): Promise<void> => {
  await apiClient.post(`/admin/notifications/${id}/read`);
};

export const markAllAdminNotificationsRead = async (): Promise<void> => {
  await apiClient.post("/admin/notifications/read-all");
};

/** Trang xử lý tương ứng với từng loại thông báo. */
export const adminNotificationTarget = (n: Pick<AdminNotification, "type">): string => {
  if (n.type === "REFUND_REQUESTED") return "/admin/refunds";
  if (n.type.startsWith("PAYMENT_REPORT")) return "/admin/payment-reports";
  return "/admin/bookings";
};

/** "Vừa xong", "5 phút trước"... từ thời điểm tạo. */
export const timeAgo = (iso?: string | null): string => {
  if (!iso) return "";
  const minutes = Math.floor((Date.now() - new Date(iso).getTime()) / 60_000);
  if (minutes < 1) return "Vừa xong";
  if (minutes < 60) return `${minutes} phút trước`;
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours} giờ trước`;
  const days = Math.floor(hours / 24);
  if (days < 7) return `${days} ngày trước`;
  return new Date(iso).toLocaleDateString("vi-VN");
};
