/**
 * Trung tâm hỗ trợ đối tác: ticket gửi đội vận hành MeGo.
 * Backend chưa có module support; endpoint dưới đây là đề xuất (docs/partner-api-contract.md).
 */

import type {
  SupportContactDto,
  SupportTicketDto,
  TicketAttachmentDto,
  TicketPriority,
  TicketRequest,
} from "../types/backend.types";
import { PARTNER_HOTLINE, PARTNER_SUPPORT_EMAIL } from "../data/partnerMock";
import { addDays, todayIso } from "../utils/formatters";
import { ensureHotelBookings } from "./partnerBookingApi";
import { mockDelay, PARTNER_USE_MOCK, PartnerApiError, partnerRequest } from "./partnerHttp";
import { currentUserEmail, nextMockId, ownedHotelIds, updateMockDb, type PartnerMockDb } from "./partnerMockDb";

/** Thời hạn tiếp nhận theo mức ưu tiên (phút) */
export const PRIORITY_SLA_MINUTES: Record<TicketPriority, number> = { LOW: 24 * 60, MEDIUM: 4 * 60, HIGH: 60, URGENT: 15 };
export const MAX_ATTACHMENTS = 5;
export const MAX_ATTACHMENT_BYTES = 25 * 1024 * 1024;
export const ALLOWED_EXTENSIONS = ["png", "jpg", "jpeg", "pdf", "json", "log", "txt"];
export const REOPEN_DAYS = 7;
const BOOKING_CODE = /^MG-\d{6}$/;

type MockTicket = SupportTicketDto & { ownerEmail: string };

const SUPPORT_CONTACT: SupportContactDto = {
  hotline: PARTNER_HOTLINE,
  email: PARTNER_SUPPORT_EMAIL,
  accountManager: { name: "Hoàng Nam", phone: "0908 123 456", workingHours: "08:00 – 22:00 hằng ngày", online: true },
};

const stripOwner = ({ ownerEmail: _owner, ...ticket }: MockTicket): SupportTicketDto => {
  void _owner;
  return structuredClone(ticket);
};

const isoAgo = (hours: number) => new Date(Date.now() - hours * 3_600_000).toISOString();
const plusMinutes = (iso: string, minutes: number) => new Date(new Date(iso).getTime() + minutes * 60_000).toISOString();

/** Lịch sử ticket mẫu cho mỗi tài khoản đối tác (sinh một lần) */
const ensureTickets = (db: PartnerMockDb, email: string) => {
  if (db.ticketOwners.includes(email)) return;
  db.ticketOwners.push(email);
  const hotelId = ownedHotelIds()[0] ?? null;
  const year = todayIso().slice(0, 4);
  const seeds: Array<Omit<MockTicket, "id" | "code" | "ownerEmail" | "slaDueAt" | "updatedAt">> = [
    {
      hotelId, category: "TECHNICAL", priority: "HIGH", subject: "Giá sửa hàng loạt chưa hiển thị trên ứng dụng khách", relatedBookingCodes: [], status: "IN_PROGRESS",
      createdAt: isoAgo(3), firstResponseAt: isoAgo(2.8), closedAt: null, assignee: { name: "Minh Tuấn", team: "Kỹ thuật tích hợp" },
      messages: [
        { id: 1, author: "PARTNER", authorName: "Chủ cơ sở", content: "Sáng nay tôi tăng 15% giá cuối tuần cho tháng sau nhưng trên ứng dụng MeGo khách vẫn thấy giá cũ.", createdAt: isoAgo(3), attachments: [{ name: "lich-gia.png", size: 412_000, mimeType: "image/png" }] },
        { id: 2, author: "MEGO", authorName: "Minh Tuấn · Kỹ thuật tích hợp", content: "Chào anh/chị, bộ đệm giá đang làm mới chậm ở một số khu vực. Đội kỹ thuật đang xử lý và sẽ cập nhật trong vòng 1 giờ.", createdAt: isoAgo(2.8), attachments: [] },
      ],
    },
    {
      hotelId: null, category: "PAYMENT", priority: "MEDIUM", subject: "Kiểm tra chênh lệch đối soát lệnh rút kỳ 1", relatedBookingCodes: [], status: "ANSWERED",
      createdAt: isoAgo(28), firstResponseAt: isoAgo(26), closedAt: null, assignee: { name: "Thùy Nga", team: "Đối soát Payout" },
      messages: [
        { id: 1, author: "PARTNER", authorName: "Chủ cơ sở", content: "Số tiền nhận được ít hơn số trên báo cáo doanh thu khoảng 1,2 triệu, nhờ MeGo kiểm tra giúp.", createdAt: isoAgo(28), attachments: [] },
        { id: 2, author: "MEGO", authorName: "Thùy Nga · Đối soát Payout", content: "Khoản chênh lệch là hoa hồng của 2 đơn khách trả tại khách sạn, được trừ vào kỳ rút này. Chi tiết xem ở Báo cáo Doanh thu, cột Hoa hồng. Anh/chị xác nhận giúp nếu đã rõ nhé.", createdAt: isoAgo(26), attachments: [] },
      ],
    },
    {
      hotelId, category: "ACCOUNT", priority: "LOW", subject: "Cập nhật người đại diện pháp luật trên hồ sơ", relatedBookingCodes: [], status: "OPEN",
      createdAt: isoAgo(1), firstResponseAt: null, closedAt: null, assignee: null,
      messages: [{ id: 1, author: "PARTNER", authorName: "Chủ cơ sở", content: "Công ty vừa thay đổi người đại diện pháp luật, tôi cần cập nhật hồ sơ và giấy phép kinh doanh mới.", createdAt: isoAgo(1), attachments: [{ name: "giay-phep-moi.pdf", size: 1_850_000, mimeType: "application/pdf" }] }],
    },
    {
      hotelId, category: "CONTENT", priority: "LOW", subject: "Thêm ảnh hồ bơi tầng thượng vào trang khách sạn", relatedBookingCodes: [], status: "CLOSED",
      createdAt: isoAgo(24 * 12), firstResponseAt: isoAgo(24 * 12 - 3), closedAt: isoAgo(24 * 11), assignee: { name: "Lan Anh", team: "Nội dung" },
      messages: [
        { id: 1, author: "PARTNER", authorName: "Chủ cơ sở", content: "Nhờ MeGo hỗ trợ đưa bộ ảnh hồ bơi mới lên đầu trang khách sạn.", createdAt: isoAgo(24 * 12), attachments: [] },
        { id: 2, author: "MEGO", authorName: "Lan Anh · Nội dung", content: "Đã cập nhật. Anh/chị cũng có thể tự sắp xếp ảnh ở mục Quản lý Khách sạn → Hình ảnh.", createdAt: isoAgo(24 * 12 - 3), attachments: [] },
        { id: 3, author: "PARTNER", authorName: "Chủ cơ sở", content: "Đã thấy, cảm ơn MeGo.", createdAt: isoAgo(24 * 11), attachments: [] },
      ],
    },
  ];
  seeds.forEach((seed) => {
    const id = nextMockId(db);
    db.tickets.push({
      ...seed,
      id,
      code: `TK-${year}-${String(id).slice(-4)}`,
      ownerEmail: email,
      slaDueAt: plusMinutes(seed.createdAt, PRIORITY_SLA_MINUTES[seed.priority]),
      updatedAt: seed.messages[seed.messages.length - 1]?.createdAt ?? seed.createdAt,
    });
  });
};

const findOwn = (db: PartnerMockDb, ticketId: number): MockTicket => {
  const ticket = db.tickets.find((item) => item.id === ticketId && item.ownerEmail === currentUserEmail());
  if (!ticket) throw new PartnerApiError("Không tìm thấy yêu cầu hỗ trợ.", 404);
  return ticket;
};

/** Kiểm tra tệp đính kèm (dùng chung cho form và mock) */
export const attachmentError = (files: Array<Pick<TicketAttachmentDto, "name" | "size">>): string | null => {
  if (files.length > MAX_ATTACHMENTS) return `Tối đa ${MAX_ATTACHMENTS} tệp.`;
  const bad = files.find((file) => !ALLOWED_EXTENSIONS.includes(file.name.split(".").pop()?.toLowerCase() ?? ""));
  if (bad) return `Không hỗ trợ định dạng của "${bad.name}".`;
  const big = files.find((file) => file.size > MAX_ATTACHMENT_BYTES);
  if (big) return `"${big.name}" vượt quá 25 MB.`;
  return null;
};

const toFormData = (json: unknown, files: File[]) => {
  const form = new FormData();
  form.append("data", new Blob([JSON.stringify(json)], { type: "application/json" }));
  files.forEach((file) => form.append("files", file));
  return form;
};

const author = () => (currentUserEmail() ? `Đối tác · ${currentUserEmail()}` : "Đối tác");

export const partnerSupportApi = {
  /** GET /api/partner/support/contact */
  async getContact(): Promise<SupportContactDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("get", "/partner/support/contact", "Không tải được thông tin liên hệ.");
    await mockDelay(150);
    return structuredClone(SUPPORT_CONTACT);
  },

  /** GET /api/partner/support/tickets */
  async listTickets(): Promise<SupportTicketDto[]> {
    if (!PARTNER_USE_MOCK) return partnerRequest("get", "/partner/support/tickets", "Không tải được lịch sử yêu cầu.");
    await mockDelay(300);
    return updateMockDb((db) => {
      const email = currentUserEmail();
      ensureTickets(db, email);
      return db.tickets.filter((item) => item.ownerEmail === email).map(stripOwner).sort((a, b) => b.updatedAt.localeCompare(a.updatedAt));
    });
  },

  /** POST /api/partner/support/tickets (multipart: part "data" = TicketRequest, part "files") */
  async createTicket(request: TicketRequest, files: File[]): Promise<SupportTicketDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("post", "/partner/support/tickets", "Không gửi được yêu cầu.", toFormData(request, files));
    await mockDelay(700);
    return updateMockDb((db) => {
      const email = currentUserEmail();
      ensureTickets(db, email);
      const subject = request.subject.trim();
      const description = request.description.trim();
      if (subject.length < 10 || subject.length > 150) throw new PartnerApiError("Tiêu đề từ 10 đến 150 ký tự.", 400);
      if (description.length < 20 || description.length > 3000) throw new PartnerApiError("Nội dung từ 20 đến 3.000 ký tự.", 400);
      if (request.hotelId !== null && !ownedHotelIds().includes(request.hotelId)) throw new PartnerApiError("Khách sạn không thuộc tài khoản.", 400);
      const codes = [...new Set(request.relatedBookingCodes.map((code) => code.trim().toUpperCase().replace(/^#/, "")).filter(Boolean))];
      const invalid = codes.find((code) => !BOOKING_CODE.test(code));
      if (invalid) throw new PartnerApiError(`Mã đơn "${invalid}" không đúng định dạng MG-xxxxxx.`, 400);
      ownedHotelIds().forEach((hotelId) => ensureHotelBookings(db, hotelId));
      const ownCodes = new Set(db.bookings.filter((item) => ownedHotelIds().includes(item.hotelId)).map((item) => item.code));
      const unknown = codes.find((code) => !ownCodes.has(code));
      if (unknown) throw new PartnerApiError(`Không tìm thấy đơn ${unknown} trong các khách sạn của bạn.`, 400);
      const problem = attachmentError(request.attachments);
      if (problem) throw new PartnerApiError(problem, 400);

      const id = nextMockId(db);
      const now = new Date().toISOString();
      const ticket: MockTicket = {
        id,
        code: `TK-${now.slice(0, 4)}-${String(id).slice(-4)}`,
        ownerEmail: email,
        hotelId: request.hotelId,
        category: request.category,
        priority: request.priority,
        subject,
        relatedBookingCodes: codes,
        status: "OPEN",
        createdAt: now,
        updatedAt: now,
        slaDueAt: plusMinutes(now, PRIORITY_SLA_MINUTES[request.priority]),
        firstResponseAt: null,
        closedAt: null,
        assignee: null,
        messages: [{ id: 1, author: "PARTNER", authorName: author(), content: description, createdAt: now, attachments: request.attachments }],
      };
      db.tickets.push(ticket);
      return stripOwner(ticket);
    });
  },

  /** POST /api/partner/support/tickets/{id}/messages (multipart: "data" = { content, attachments }, "files") */
  async reply(ticketId: number, content: string, attachments: TicketAttachmentDto[], files: File[]): Promise<SupportTicketDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("post", `/partner/support/tickets/${ticketId}/messages`, "Không gửi được tin nhắn.", toFormData({ content, attachments }, files));
    await mockDelay(450);
    return updateMockDb((db) => {
      const ticket = findOwn(db, ticketId);
      if (ticket.status === "CLOSED") throw new PartnerApiError("Yêu cầu đã đóng, hãy mở lại trước khi trao đổi tiếp.", 400);
      const text = content.trim();
      if (text.length < 2 || text.length > 3000) throw new PartnerApiError("Tin nhắn từ 2 đến 3.000 ký tự.", 400);
      const problem = attachmentError(attachments);
      if (problem) throw new PartnerApiError(problem, 400);
      const now = new Date().toISOString();
      ticket.messages.push({ id: ticket.messages.length + 1, author: "PARTNER", authorName: author(), content: text, createdAt: now, attachments });
      // Đối tác phản hồi lại câu trả lời của MeGo → quay về MeGo xử lý tiếp
      if (ticket.status === "ANSWERED") ticket.status = "IN_PROGRESS";
      ticket.updatedAt = now;
      return stripOwner(ticket);
    });
  },

  /** POST /api/partner/support/tickets/{id}/close : đối tác xác nhận đã được giải quyết */
  async close(ticketId: number): Promise<SupportTicketDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("post", `/partner/support/tickets/${ticketId}/close`, "Không đóng được yêu cầu.");
    await mockDelay(350);
    return updateMockDb((db) => {
      const ticket = findOwn(db, ticketId);
      if (ticket.status === "CLOSED") throw new PartnerApiError("Yêu cầu đã đóng.", 400);
      const now = new Date().toISOString();
      Object.assign(ticket, { status: "CLOSED", closedAt: now, updatedAt: now });
      return stripOwner(ticket);
    });
  },

  /** POST /api/partner/support/tickets/{id}/reopen : trong vòng 7 ngày sau khi đóng */
  async reopen(ticketId: number): Promise<SupportTicketDto> {
    if (!PARTNER_USE_MOCK) return partnerRequest("post", `/partner/support/tickets/${ticketId}/reopen`, "Không mở lại được yêu cầu.");
    await mockDelay(350);
    return updateMockDb((db) => {
      const ticket = findOwn(db, ticketId);
      if (ticket.status !== "CLOSED" || !ticket.closedAt) throw new PartnerApiError("Yêu cầu chưa đóng.", 400);
      if (ticket.closedAt.slice(0, 10) < addDays(todayIso(), -REOPEN_DAYS)) throw new PartnerApiError(`Chỉ mở lại trong ${REOPEN_DAYS} ngày sau khi đóng; hãy tạo yêu cầu mới.`, 400);
      Object.assign(ticket, { status: "IN_PROGRESS", closedAt: null, updatedAt: new Date().toISOString() });
      return stripOwner(ticket);
    });
  },
};

export default partnerSupportApi;
