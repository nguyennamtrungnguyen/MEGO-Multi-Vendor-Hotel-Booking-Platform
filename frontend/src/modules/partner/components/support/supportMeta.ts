import type { TicketAttachmentDto, TicketCategory, TicketPriority, TicketStatus } from "../../types/backend.types";

export const CATEGORY_LABELS: Record<TicketCategory, string> = {
  TECHNICAL: "Kỹ thuật & đồng bộ giá/tồn kho",
  BOOKING: "Đơn đặt phòng & khách",
  PAYMENT: "Thanh toán, đối soát & rút tiền",
  ACCOUNT: "Tài khoản & hồ sơ đối tác",
  CONTENT: "Nội dung & hình ảnh khách sạn",
  OTHER: "Khác",
};

export const PRIORITY_META: Record<TicketPriority, { label: string; sla: string; className: string }> = {
  LOW: { label: "Bình thường", sla: "Tiếp nhận trong 24 giờ", className: "bg-slate-100 text-slate-600 dark:bg-white/10" },
  MEDIUM: { label: "Trung bình", sla: "Tiếp nhận trong 4 giờ", className: "bg-blue-50 text-[#004CCD] dark:bg-blue-500/20 dark:text-blue-300" },
  HIGH: { label: "Cao", sla: "Tiếp nhận trong 1 giờ", className: "bg-amber-50 text-amber-700 dark:bg-amber-400/15 dark:text-amber-300" },
  URGENT: { label: "Khẩn cấp", sla: "Tiếp nhận trong 15 phút · trực 24/7", className: "bg-red-50 text-red-600 dark:bg-red-500/15 dark:text-red-300" },
};

export const STATUS_META: Record<TicketStatus, { label: string; className: string }> = {
  OPEN: { label: "Chờ tiếp nhận", className: "bg-amber-50 text-amber-700 dark:bg-amber-400/15 dark:text-amber-300" },
  IN_PROGRESS: { label: "Đang xử lý", className: "bg-blue-50 text-[#004CCD] dark:bg-blue-500/20 dark:text-blue-300" },
  ANSWERED: { label: "Đã trả lời · chờ bạn xác nhận", className: "bg-violet-50 text-violet-700 dark:bg-violet-500/20 dark:text-violet-300" },
  CLOSED: { label: "Đã đóng", className: "bg-slate-100 text-slate-500 dark:bg-white/10" },
};

export const toAttachments = (files: File[]): TicketAttachmentDto[] =>
  files.map((file) => ({ name: file.name, size: file.size, mimeType: file.type || "application/octet-stream" }));

export const fileSize = (bytes: number) =>
  bytes >= 1024 * 1024 ? `${(bytes / (1024 * 1024)).toFixed(1).replace(".", ",")} MB` : `${Math.max(1, Math.round(bytes / 1024))} KB`;
