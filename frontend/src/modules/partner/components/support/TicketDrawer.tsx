import { useState } from "react";
import { Link } from "react-router-dom";
import { toast } from "react-toastify";
import DescriptionOutlined from "@mui/icons-material/DescriptionOutlined";
import SendOutlined from "@mui/icons-material/SendOutlined";
import partnerSupportApi, { attachmentError, REOPEN_DAYS } from "../../services/partnerSupportApi";
import type { HotelSummaryDto, SupportTicketDto } from "../../types/backend.types";
import { addDays, formatDate, formatTime, todayIso } from "../../utils/formatters";
import Overlay from "../shared/Overlay";
import AttachmentPicker from "./AttachmentPicker";
import { CATEGORY_LABELS, fileSize, PRIORITY_META, STATUS_META, toAttachments } from "./supportMeta";

interface TicketDrawerProps {
  ticket: SupportTicketDto;
  hotels: HotelSummaryDto[];
  onClose: () => void;
  onChange: (ticket: SupportTicketDto) => void;
}

/** Chi tiết ticket: hội thoại với MeGo, gửi thêm thông tin, đóng / mở lại. Mount lại cho mỗi ticket (key). */
export const TicketDrawer = ({ ticket, hotels, onClose, onChange }: TicketDrawerProps) => {
  const [message, setMessage] = useState("");
  const [files, setFiles] = useState<File[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const closed = ticket.status === "CLOSED";
  const canReopen = closed && !!ticket.closedAt && ticket.closedAt.slice(0, 10) >= addDays(todayIso(), -REOPEN_DAYS);
  const hotelName = ticket.hotelId === null ? "Toàn bộ tài khoản" : hotels.find((hotel) => hotel.id === ticket.hotelId)?.name ?? `Khách sạn #${ticket.hotelId}`;

  const run = async (action: () => Promise<SupportTicketDto>, success: string) => {
    setBusy(true);
    try {
      onChange(await action());
      toast.success(success);
      return true;
    } catch (err) {
      setError(err instanceof Error ? err.message : "Thao tác không thành công.");
      return false;
    } finally {
      setBusy(false);
    }
  };

  const send = async () => {
    if (message.trim().length < 2) return setError("Nhập nội dung tin nhắn.");
    const problem = attachmentError(files);
    if (problem) return setError(problem);
    if (await run(() => partnerSupportApi.reply(ticket.id, message, toAttachments(files), files), "Đã gửi tin nhắn tới MeGo.")) {
      setMessage("");
      setFiles([]);
      setError(null);
    }
  };

  const closeTicket = () => {
    if (!window.confirm(`Xác nhận vấn đề của ${ticket.code} đã được giải quyết và đóng yêu cầu?`)) return;
    void run(() => partnerSupportApi.close(ticket.id), `Đã đóng ${ticket.code}.`);
  };

  return (
    <Overlay open onClose={onClose} variant="drawer" widthClass="max-w-xl" title={`${ticket.code} · ${ticket.subject}`} subtitle={`${CATEGORY_LABELS[ticket.category]} · ${hotelName}`}>
      <div className="space-y-4">
        <div className="flex flex-wrap gap-2 text-xs">
          <span className={`rounded-full px-2.5 py-1 font-bold ${STATUS_META[ticket.status].className}`}>{STATUS_META[ticket.status].label}</span>
          <span className={`rounded-full px-2.5 py-1 font-bold ${PRIORITY_META[ticket.priority].className}`}>Ưu tiên: {PRIORITY_META[ticket.priority].label}</span>
          <span className="rounded-full bg-slate-100 px-2.5 py-1 font-semibold text-slate-600 dark:bg-white/10">
            {ticket.assignee ? `Phụ trách: ${ticket.assignee.name} (${ticket.assignee.team})` : "Chưa có người tiếp nhận"}
          </span>
        </div>
        <dl className="grid grid-cols-2 gap-3 rounded-2xl bg-slate-50 p-3 text-xs dark:bg-white/5">
          <div><dt className="text-slate-500">Tạo lúc</dt><dd className="font-semibold text-slate-800">{formatTime(ticket.createdAt)} {formatDate(ticket.createdAt)}</dd></div>
          <div><dt className="text-slate-500">{ticket.firstResponseAt ? "Phản hồi đầu tiên" : "Hạn tiếp nhận"}</dt><dd className="font-semibold text-slate-800">{formatTime(ticket.firstResponseAt ?? ticket.slaDueAt)} {formatDate(ticket.firstResponseAt ?? ticket.slaDueAt)}</dd></div>
          {ticket.relatedBookingCodes.length > 0 && (
            <div className="col-span-2">
              <dt className="text-slate-500">Đơn liên quan</dt>
              <dd className="mt-0.5 flex flex-wrap gap-1.5">
                {ticket.relatedBookingCodes.map((code) => <Link key={code} to={`/partner/bookings?q=${code}`} onClick={onClose} className="font-mono font-bold text-[#1677FF] hover:underline">#{code}</Link>)}
              </dd>
            </div>
          )}
        </dl>

        <ol className="space-y-3" aria-label="Hội thoại">
          {ticket.messages.map((item) => (
            <li key={item.id} className={`flex ${item.author === "PARTNER" ? "justify-end" : "justify-start"}`}>
              <div className={`max-w-[85%] rounded-2xl px-4 py-3 text-sm ${item.author === "PARTNER" ? "rounded-br-md bg-[#1677FF] text-white" : "rounded-bl-md bg-slate-100 text-slate-800 dark:bg-white/10"}`}>
                <p className={`mb-1 text-[11px] font-semibold ${item.author === "PARTNER" ? "text-blue-100" : "text-slate-500"}`}>{item.authorName} · {formatTime(item.createdAt)} {formatDate(item.createdAt)}</p>
                <p className="whitespace-pre-line leading-relaxed">{item.content}</p>
                {item.attachments.length > 0 && (
                  <ul className="mt-2 space-y-1">
                    {item.attachments.map((file) => (
                      <li key={file.name} className={`flex items-center gap-1 text-xs ${item.author === "PARTNER" ? "text-blue-50" : "text-slate-600"}`}>
                        <DescriptionOutlined sx={{ fontSize: 14 }} /> {file.name} · {fileSize(file.size)}
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            </li>
          ))}
        </ol>

        {closed ? (
          <div className="rounded-2xl border border-slate-200 p-4 text-sm text-slate-600">
            <p>Yêu cầu đã đóng {ticket.closedAt ? `lúc ${formatTime(ticket.closedAt)} ${formatDate(ticket.closedAt)}` : ""}.</p>
            {canReopen ? (
              <button type="button" disabled={busy} onClick={() => { void run(() => partnerSupportApi.reopen(ticket.id), `Đã mở lại ${ticket.code}.`); }} className="mt-2 rounded-xl border border-slate-200 px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50">
                Mở lại yêu cầu
              </button>
            ) : (
              <p className="mt-1 text-xs text-slate-500">Quá {REOPEN_DAYS} ngày sau khi đóng: hãy tạo yêu cầu mới nếu vấn đề tái diễn.</p>
            )}
          </div>
        ) : (
          <div className="space-y-2 rounded-2xl border border-slate-200 p-3">
            <textarea aria-label="Tin nhắn gửi MeGo" value={message} onChange={(event) => { setMessage(event.target.value); setError(null); }} rows={3} maxLength={3000} placeholder="Bổ sung thông tin hoặc trả lời MeGo..." className="w-full resize-y rounded-xl border border-slate-200 bg-slate-50/60 px-3 py-2 text-sm outline-none focus:border-[#1677FF] focus:bg-white" />
            <AttachmentPicker compact files={files} onChange={(next) => { setFiles(next); setError(attachmentError(next)); }} />
            {error && <p role="alert" className="text-xs font-semibold text-red-500">{error}</p>}
            <div className="flex flex-wrap justify-between gap-2">
              <button type="button" disabled={busy} onClick={closeTicket} className="rounded-xl px-3 py-2 text-sm font-semibold text-emerald-700 hover:bg-emerald-50 disabled:opacity-50 dark:text-emerald-300">
                Đã giải quyết · đóng yêu cầu
              </button>
              <button type="button" disabled={busy} onClick={() => { void send(); }} className="inline-flex items-center gap-1.5 rounded-xl bg-[#004CCD] px-4 py-2 text-sm font-semibold text-white hover:bg-[#003db3] disabled:opacity-60">
                <SendOutlined sx={{ fontSize: 17 }} /> Gửi
              </button>
            </div>
          </div>
        )}
      </div>
    </Overlay>
  );
};

export default TicketDrawer;
