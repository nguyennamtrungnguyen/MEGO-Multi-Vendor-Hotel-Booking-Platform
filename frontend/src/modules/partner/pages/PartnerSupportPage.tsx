import { useEffect, useMemo, useState } from "react";
import { useSearchParams } from "react-router-dom";
import ChevronRightOutlined from "@mui/icons-material/ChevronRightOutlined";
import EmailOutlined from "@mui/icons-material/EmailOutlined";
import PhoneInTalkOutlined from "@mui/icons-material/PhoneInTalkOutlined";
import SearchOutlined from "@mui/icons-material/SearchOutlined";
import { usePartnerHotel } from "../components/layout/hotelContext";
import LoadError from "../components/shared/LoadError";
import TicketDrawer from "../components/support/TicketDrawer";
import TicketForm, { type TicketPrefill } from "../components/support/TicketForm";
import { CATEGORY_LABELS, PRIORITY_META, STATUS_META } from "../components/support/supportMeta";
import partnerSupportApi from "../services/partnerSupportApi";
import type { SupportContactDto, SupportTicketDto, TicketCategory, TicketStatus } from "../types/backend.types";
import { formatRelativeTime, nameInitials } from "../utils/formatters";

type Tab = "ALL" | "ACTIVE" | "ANSWERED" | "CLOSED";

const TAB_MATCH: Record<Tab, (status: TicketStatus) => boolean> = {
  ALL: () => true,
  ACTIVE: (status) => status === "OPEN" || status === "IN_PROGRESS",
  ANSWERED: (status) => status === "ANSWERED",
  CLOSED: (status) => status === "CLOSED",
};

const TABS: Array<{ value: Tab; label: string }> = [
  { value: "ALL", label: "Tất cả" },
  { value: "ACTIVE", label: "Đang xử lý" },
  { value: "ANSWERED", label: "Chờ bạn xác nhận" },
  { value: "CLOSED", label: "Đã đóng" },
];

const minutesLabel = (minutes: number) => (minutes < 60 ? `${Math.round(minutes)} phút` : `${(minutes / 60).toLocaleString("vi-VN", { maximumFractionDigits: 1 })} giờ`);

export const PartnerSupportPage = () => {
  const { hotels, selectedHotel } = usePartnerHotel();
  const [params] = useSearchParams();
  const [requestId, setRequestId] = useState(1);
  const [state, setState] = useState<{ key: number; tickets: SupportTicketDto[] | null; contact: SupportContactDto | null; error: string | null }>({ key: 0, tickets: null, contact: null, error: null });
  const [tab, setTab] = useState<Tab>("ALL");
  const [query, setQuery] = useState("");
  const [openId, setOpenId] = useState<number | null>(null);

  // Cho phép trang khác mở sẵn form, VD: /partner/support?category=ACCOUNT&subject=...
  const prefill = useMemo<TicketPrefill>(() => {
    const category = params.get("category") as TicketCategory | null;
    return {
      category: category && category in CATEGORY_LABELS ? category : undefined,
      subject: params.get("subject") ?? undefined,
      bookingCode: params.get("booking") ?? undefined,
    };
  }, [params]);

  useEffect(() => {
    document.title = "Trung tâm hỗ trợ | MeGo Partner";
  }, []);

  useEffect(() => {
    let cancelled = false;
    Promise.all([partnerSupportApi.listTickets(), partnerSupportApi.getContact()])
      .then(([tickets, contact]) => { if (!cancelled) setState({ key: requestId, tickets, contact, error: null }); })
      .catch((error: unknown) => { if (!cancelled) setState({ key: requestId, tickets: null, contact: null, error: error instanceof Error ? error.message : "Không tải được trung tâm hỗ trợ." }); });
    return () => { cancelled = true; };
  }, [requestId]);

  const tickets = useMemo(() => state.tickets ?? [], [state.tickets]);
  const visible = useMemo(() => {
    const keyword = query.trim().toLowerCase();
    return tickets.filter((item) => TAB_MATCH[tab](item.status) && (!keyword || `${item.code} ${item.subject}`.toLowerCase().includes(keyword)));
  }, [tickets, tab, query]);

  const upsert = (ticket: SupportTicketDto) =>
    setState((current) => ({
      ...current,
      tickets: current.tickets?.some((item) => item.id === ticket.id)
        ? current.tickets.map((item) => (item.id === ticket.id ? ticket : item))
        : [ticket, ...(current.tickets ?? [])],
    }));

  if (state.error && state.key === requestId) return <LoadError message={state.error} onRetry={() => setRequestId((id) => id + 1)} />;
  if (!state.tickets || !state.contact) return <div className="h-96 animate-pulse rounded-3xl bg-white" aria-busy="true" aria-label="Đang tải trung tâm hỗ trợ" />;

  const { contact } = state;
  const active = tickets.filter((item) => item.status !== "CLOSED");
  const urgent = active.filter((item) => item.priority === "URGENT" || item.priority === "HIGH").length;
  const waitingYou = tickets.filter((item) => item.status === "ANSWERED").length;
  const responded = tickets.filter((item) => item.firstResponseAt);
  const avgFirstResponse = responded.length
    ? responded.reduce((sum, item) => sum + (new Date(item.firstResponseAt ?? item.createdAt).getTime() - new Date(item.createdAt).getTime()) / 60_000, 0) / responded.length
    : null;
  const openTicket = tickets.find((item) => item.id === openId) ?? null;

  return (
    <div className="space-y-5">
      <section className="flex flex-col gap-3 rounded-3xl border border-slate-200/80 bg-white p-5 sm:flex-row sm:items-center sm:justify-between sm:p-6">
        <div>
          <h1 className="text-2xl font-extrabold tracking-tight text-slate-900 sm:text-[28px]">Trung tâm hỗ trợ</h1>
          <p className="mt-1 text-sm text-slate-500">Gửi yêu cầu tới đội vận hành MeGo và theo dõi tiến độ xử lý</p>
        </div>
        <a href={`tel:${contact.hotline.replace(/\D/g, "").slice(0, 8)}`} className="inline-flex items-center gap-2 self-start rounded-xl bg-red-50 px-3.5 py-2 text-sm font-bold text-red-600 hover:bg-red-100 dark:bg-red-500/15 dark:text-red-300 sm:self-auto">
          <PhoneInTalkOutlined sx={{ fontSize: 18 }} /> Hotline kỹ thuật khẩn: {contact.hotline}
        </a>
      </section>

      <section className="grid grid-cols-1 gap-4 md:grid-cols-3" aria-label="Tổng quan hỗ trợ">
        <div className="rounded-2xl border border-slate-200/80 bg-white p-4">
          <p className="text-xs font-semibold text-slate-500">Yêu cầu đang mở</p>
          <p className="mt-1 text-2xl font-extrabold text-slate-900">{active.length}</p>
          <p className="text-xs text-slate-500">{urgent} ưu tiên cao/khẩn · {waitingYou} chờ bạn xác nhận</p>
        </div>
        <div className="rounded-2xl border border-slate-200/80 bg-white p-4">
          <p className="text-xs font-semibold text-slate-500">Thời gian phản hồi đầu tiên (TB)</p>
          <p className="mt-1 text-2xl font-extrabold text-slate-900">{avgFirstResponse === null ? "—" : minutesLabel(avgFirstResponse)}</p>
          <p className="text-xs text-slate-500">Tính trên {responded.length} yêu cầu của bạn</p>
        </div>
        <div className="flex items-center gap-3 rounded-2xl border border-slate-200/80 bg-white p-4">
          <span className="relative flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-blue-100 font-bold text-[#1677FF]">
            {nameInitials(contact.accountManager.name)}
            {contact.accountManager.online && <span className="absolute bottom-0 right-0 h-3 w-3 rounded-full border-2 border-white bg-emerald-500" aria-label="Đang trực tuyến" />}
          </span>
          <div className="min-w-0 text-sm">
            <p className="text-xs font-semibold text-slate-500">Chuyên viên phụ trách tài khoản</p>
            <p className="font-bold text-slate-900">{contact.accountManager.name}</p>
            <p className="text-xs text-slate-600"><a href={`tel:${contact.accountManager.phone.replace(/\s/g, "")}`} className="hover:text-[#1677FF]">{contact.accountManager.phone}</a> · {contact.accountManager.workingHours}</p>
            <a href={`mailto:${contact.email}`} className="inline-flex items-center gap-1 text-xs text-[#1677FF] hover:underline"><EmailOutlined sx={{ fontSize: 13 }} /> {contact.email}</a>
          </div>
        </div>
      </section>

      <div className="grid grid-cols-1 gap-5 xl:grid-cols-[minmax(0,1fr)_420px]">
        <TicketForm key={params.toString()} hotels={hotels} defaultHotelId={selectedHotel?.id ?? null} prefill={prefill} onCreated={(ticket) => { upsert(ticket); setTab("ALL"); }} />

        <section className="rounded-3xl border border-slate-200/80 bg-white p-5 xl:sticky xl:top-24 xl:self-start">
          <h2 className="text-lg font-bold text-slate-900">Lịch sử yêu cầu <span className="text-sm font-semibold text-slate-400">({tickets.length})</span></h2>
          <label className="relative mt-3 block">
            <span className="sr-only">Tìm theo mã hoặc tiêu đề</span>
            <SearchOutlined sx={{ fontSize: 18 }} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <input value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Mã ticket, tiêu đề..." className="w-full rounded-xl border border-slate-200 bg-slate-50 py-2 pl-9 pr-3 text-sm outline-none focus:border-[#1677FF] focus:bg-white" />
          </label>
          <div role="tablist" aria-label="Lọc yêu cầu" className="-mx-1 mt-3 flex gap-1 overflow-x-auto px-1 pb-1">
            {TABS.map((item) => (
              <button key={item.value} type="button" role="tab" aria-selected={tab === item.value} onClick={() => setTab(item.value)} className={`whitespace-nowrap rounded-lg px-2.5 py-1.5 text-xs font-semibold ${tab === item.value ? "bg-[#1677FF] text-white" : "text-slate-600 hover:bg-slate-100"}`}>
                {item.label} ({tickets.filter((ticket) => TAB_MATCH[item.value](ticket.status)).length})
              </button>
            ))}
          </div>
          {visible.length === 0 ? (
            <p className="mt-4 rounded-2xl border border-dashed border-slate-300 px-4 py-8 text-center text-sm text-slate-500">Không có yêu cầu phù hợp.</p>
          ) : (
            <ul className="mt-3 max-h-[640px] space-y-2 overflow-y-auto pr-1">
              {visible.map((ticket) => (
                <li key={ticket.id}>
                  <button type="button" onClick={() => setOpenId(ticket.id)} className="w-full rounded-2xl border border-slate-200 p-3 text-left hover:border-[#1677FF] hover:shadow-sm">
                    <div className="flex flex-wrap items-center gap-1.5 text-[11px]">
                      <span className="font-mono font-bold text-[#1677FF]">#{ticket.code}</span>
                      <span className={`rounded-full px-2 py-0.5 font-bold ${PRIORITY_META[ticket.priority].className}`}>{PRIORITY_META[ticket.priority].label}</span>
                      <span className="text-slate-500">{CATEGORY_LABELS[ticket.category]}</span>
                    </div>
                    <p className="mt-1 line-clamp-2 text-sm font-semibold text-slate-900">{ticket.subject}</p>
                    <div className="mt-2 flex flex-wrap items-center justify-between gap-2 text-xs">
                      <span className={`rounded-full px-2 py-0.5 font-semibold ${STATUS_META[ticket.status].className}`}>{STATUS_META[ticket.status].label}</span>
                      <span className="flex items-center gap-1 text-slate-500">
                        {ticket.assignee ? ticket.assignee.name : "Chưa tiếp nhận"} · {formatRelativeTime(ticket.updatedAt)} <ChevronRightOutlined sx={{ fontSize: 16 }} />
                      </span>
                    </div>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>

      {openTicket && <TicketDrawer key={openTicket.id} ticket={openTicket} hotels={hotels} onClose={() => setOpenId(null)} onChange={upsert} />}
    </div>
  );
};

export default PartnerSupportPage;
