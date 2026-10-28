import { useState, type FormEvent } from "react";
import { toast } from "react-toastify";
import SendOutlined from "@mui/icons-material/SendOutlined";
import SupportAgentOutlined from "@mui/icons-material/SupportAgentOutlined";
import partnerSupportApi, { attachmentError } from "../../services/partnerSupportApi";
import type { HotelSummaryDto, SupportTicketDto, TicketCategory, TicketPriority } from "../../types/backend.types";
import { inputClassName } from "../onboarding/formStyles";
import AttachmentPicker from "./AttachmentPicker";
import { CATEGORY_LABELS, PRIORITY_META, toAttachments } from "./supportMeta";

export interface TicketPrefill {
  category?: TicketCategory;
  subject?: string;
  bookingCode?: string;
}

type Errors = Partial<Record<"subject" | "description" | "codes" | "files", string>>;

const BOOKING_CODE = /^MG-\d{6}$/;

const splitCodes = (value: string) => value.split(/[\s,;]+/).map((code) => code.trim().toUpperCase().replace(/^#/, "")).filter(Boolean);

export const TicketForm = ({ hotels, defaultHotelId, prefill, onCreated }: { hotels: HotelSummaryDto[]; defaultHotelId: number | null; prefill: TicketPrefill; onCreated: (ticket: SupportTicketDto) => void }) => {
  const [hotelId, setHotelId] = useState<number | null>(defaultHotelId);
  const [category, setCategory] = useState<TicketCategory>(prefill.category ?? "TECHNICAL");
  const [priority, setPriority] = useState<TicketPriority>("LOW");
  const [subject, setSubject] = useState(prefill.subject ?? "");
  const [codes, setCodes] = useState(prefill.bookingCode ?? "");
  const [description, setDescription] = useState("");
  const [files, setFiles] = useState<File[]>([]);
  const [errors, setErrors] = useState<Errors>({});
  const [saving, setSaving] = useState(false);

  const validate = (): Errors => {
    const next: Errors = {};
    if (subject.trim().length < 10 || subject.trim().length > 150) next.subject = "Tiêu đề từ 10 đến 150 ký tự.";
    if (description.trim().length < 20) next.description = "Mô tả tối thiểu 20 ký tự để MeGo xử lý nhanh hơn.";
    const invalid = splitCodes(codes).find((code) => !BOOKING_CODE.test(code));
    if (invalid) next.codes = `"${invalid}" không đúng định dạng MG-xxxxxx.`;
    const fileProblem = attachmentError(files);
    if (fileProblem) next.files = fileProblem;
    return next;
  };

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    const next = validate();
    setErrors(next);
    if (Object.keys(next).length) return;
    if (priority === "URGENT" && !window.confirm("Mức Khẩn cấp dành cho sự cố đang chặn bán phòng hoặc ảnh hưởng khách đang lưu trú. Gửi yêu cầu khẩn cấp?")) return;
    setSaving(true);
    try {
      const ticket = await partnerSupportApi.createTicket({
        hotelId, category, priority, subject, description, relatedBookingCodes: splitCodes(codes), attachments: toAttachments(files),
      }, files);
      toast.success(`Đã gửi yêu cầu ${ticket.code}. ${PRIORITY_META[priority].sla}.`);
      setSubject("");
      setCodes("");
      setDescription("");
      setFiles([]);
      setPriority("LOW");
      onCreated(ticket);
    } catch (error) {
      const message = error instanceof Error ? error.message : "Không gửi được yêu cầu.";
      setErrors(/đơn/i.test(message) ? { codes: message } : /tệp|MB|định dạng/i.test(message) ? { files: message } : { description: message });
    } finally {
      setSaving(false);
    }
  };

  const errorText = (key: keyof Errors) => errors[key] && <p className="mt-1 text-xs font-semibold text-red-500">{errors[key]}</p>;

  return (
    <form onSubmit={handleSubmit} noValidate className="min-w-0 space-y-4 rounded-3xl border border-slate-200/80 bg-white p-5 sm:p-6">
      <h2 className="flex items-center gap-2 text-lg font-bold text-slate-900"><SupportAgentOutlined className="text-[#1677FF]" /> Tạo yêu cầu hỗ trợ</h2>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 [&>*]:min-w-0">
        <label className="block text-sm font-semibold text-slate-700">
          Danh mục
          <select value={category} onChange={(event) => setCategory(event.target.value as TicketCategory)} className={`${inputClassName(false, false)} mt-1.5`}>
            {(Object.keys(CATEGORY_LABELS) as TicketCategory[]).map((value) => <option key={value} value={value}>{CATEGORY_LABELS[value]}</option>)}
          </select>
        </label>
        <label className="block text-sm font-semibold text-slate-700">
          Cơ sở liên quan
          <select value={hotelId ?? ""} onChange={(event) => setHotelId(event.target.value ? Number(event.target.value) : null)} className={`${inputClassName(false, false)} mt-1.5`}>
            <option value="">Toàn bộ tài khoản đối tác</option>
            {hotels.map((hotel) => <option key={hotel.id} value={hotel.id}>{hotel.name}</option>)}
          </select>
        </label>
      </div>

      <fieldset>
        <legend className="mb-1.5 text-sm font-semibold text-slate-700">Mức độ ưu tiên</legend>
        <div className="grid grid-cols-2 gap-2">
          {(Object.keys(PRIORITY_META) as TicketPriority[]).map((value) => (
            <label key={value} className={`cursor-pointer rounded-xl border px-3 py-2 ${priority === value ? (value === "URGENT" ? "border-red-400 bg-red-50/70 dark:bg-red-500/10" : "border-[#1677FF] bg-blue-50/60 dark:bg-blue-500/10") : "border-slate-200 hover:border-blue-300"}`}>
              <input type="radio" name="ticket-priority" value={value} checked={priority === value} onChange={() => setPriority(value)} className="sr-only" />
              <span className={`block text-sm font-semibold ${value === "URGENT" ? "text-red-600" : "text-slate-800"}`}>{PRIORITY_META[value].label}</span>
              <span className="block text-xs text-slate-500">{PRIORITY_META[value].sla}</span>
            </label>
          ))}
        </div>
      </fieldset>

      <label className="block text-sm font-semibold text-slate-700">
        Tiêu đề <span className="text-red-500">*</span>
        <input value={subject} maxLength={150} onChange={(event) => { setSubject(event.target.value); setErrors({ ...errors, subject: undefined }); }} placeholder="VD: Giá phòng không cập nhật trên ứng dụng" className={`${inputClassName(!!errors.subject, false)} mt-1.5 font-normal`} />
        {errorText("subject")}
      </label>

      <label className="block text-sm font-semibold text-slate-700">
        Mã đơn liên quan <span className="font-normal text-slate-500">(không bắt buộc)</span>
        <input value={codes} onChange={(event) => { setCodes(event.target.value); setErrors({ ...errors, codes: undefined }); }} placeholder="VD: MG-014100, MG-014137" className={`${inputClassName(!!errors.codes, false)} mt-1.5 font-mono font-normal`} />
        {errorText("codes")}
      </label>

      <label className="block text-sm font-semibold text-slate-700">
        Mô tả chi tiết <span className="text-red-500">*</span>
        <textarea value={description} maxLength={3000} rows={5} onChange={(event) => { setDescription(event.target.value); setErrors({ ...errors, description: undefined }); }} placeholder="Mô tả sự cố, thời điểm xảy ra, các bước đã thử..." className={`${inputClassName(!!errors.description, false)} mt-1.5 resize-y font-normal leading-relaxed`} />
        <span className="flex justify-between">{errorText("description") ?? <span />}<span className="mt-1 text-xs font-normal text-slate-400">{description.trim().length}/3000</span></span>
      </label>

      <div>
        <p className="mb-1.5 text-sm font-semibold text-slate-700">Tệp đính kèm</p>
        <AttachmentPicker files={files} onChange={(next) => { setFiles(next); setErrors({ ...errors, files: attachmentError(next) ?? undefined }); }} />
        {errorText("files")}
      </div>

      <div className="flex justify-end">
        <button type="submit" disabled={saving} className={`inline-flex items-center gap-2 rounded-xl px-5 py-2.5 text-sm font-semibold text-white disabled:opacity-60 ${priority === "URGENT" ? "bg-red-500 hover:bg-red-600" : "bg-[#004CCD] hover:bg-[#003db3]"}`}>
          {saving ? <span className="h-4 w-4 animate-spin rounded-full border-2 border-white border-t-transparent" /> : <SendOutlined sx={{ fontSize: 18 }} />}
          {saving ? "Đang gửi..." : "Gửi yêu cầu"}
        </button>
      </div>
    </form>
  );
};

export default TicketForm;
