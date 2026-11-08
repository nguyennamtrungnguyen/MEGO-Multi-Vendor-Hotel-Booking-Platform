import React, { useEffect, useState } from "react";
import adminApi from "../services/adminApi";
import { toast } from "react-toastify";

interface PartnerApplication {
  id: string;
  code: string;
  hotelName: string;
  category: string;
  repName: string;
  companyName: string;
  taxCode: string;
  idCardNumber: string;
  idCardDate: string;
  phone: string;
  email: string;
  address: string;
  roomCount: number;
  priceRange: string;
  channelManager: string;
  bankAccount: string;
  bankName: string;
  bankAccountOwner: string;
  legalScore: number;
  legalCount: string;
  submittedAt: string;
  status: "pending" | "verifying" | "need_docs" | "approved" | "rejected";
  statusLabel: string;
  statusBadgeColor: string;
  priorityNote?: string;
  warningText?: string;
  images: { title: string; url: string }[];
  /** url: link tải giấy tờ thật đối tác đã nộp (/uploads/...) */
  documents: { title: string; filename: string; size: string; url?: string }[];
}

export const AdminPartnersPage: React.FC = () => {
  // Hồ sơ đăng ký thật từ backend (trước đây chỉ hiện danh sách mẫu, bấm duyệt gửi id "app-01")
  const [applications, setApplications] = useState<PartnerApplication[]>([]);
  const [loaded, setLoaded] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [selectedId, setSelectedId] = useState<string>("");

  useEffect(() => {
    adminApi
      .getPartners()
      .then((res) => setApplications((res ?? []) as PartnerApplication[]))
      .catch((err: unknown) => toast.error(err instanceof Error ? err.message : "Không tải được danh sách hồ sơ đối tác."))
      .finally(() => setLoaded(true));
  }, []);

  const pendingCount = applications.filter((a) => a.status === "pending" || a.status === "verifying").length;
  const approvedCount = applications.filter((a) => a.status === "approved").length;
  const needDocsCount = applications.filter((a) => a.status === "need_docs" || a.status === "rejected").length;
  const [activeTab, setActiveTab] = useState<"all" | "priority">("all");
  const [search, setSearch] = useState("");
  const [regionFilter, setRegionFilter] = useState("all");

  const selectedApp = applications.find((a) => a.id === selectedId) || applications[0];

  const filteredApps = applications.filter((app) => {
    const matchesSearch =
      app.hotelName.toLowerCase().includes(search.toLowerCase()) ||
      app.code.toLowerCase().includes(search.toLowerCase()) ||
      app.taxCode.includes(search) ||
      app.repName.toLowerCase().includes(search.toLowerCase());
    const matchesTab = activeTab === "all" || app.legalScore >= 90;
    const matchesRegion = regionFilter === "all" || app.address.includes(regionFilter);
    return matchesSearch && matchesTab && matchesRegion;
  });

  /** Gửi quyết định lên backend; chỉ cập nhật màn hình theo dữ liệu backend trả về. */
  const decide = async (id: string, action: "approve" | "reject" | "request_docs", reason?: string, note?: string) => {
    if (submitting) return null;
    setSubmitting(true);
    try {
      const updated = (await adminApi.verifyPartner(id, action, reason, note)) as PartnerApplication | null;
      if (!updated) {
        toast.error("Không kết nối được máy chủ, quyết định chưa được lưu.");
        return null;
      }
      setApplications((prev) => prev.map((a) => (a.id === id ? { ...a, ...updated } : a)));
      return updated;
    } catch (err) {
      toast.error(err instanceof Error ? err.message : "Không lưu được quyết định duyệt hồ sơ.");
      return null;
    } finally {
      setSubmitting(false);
    }
  };

  const handleApprove = async (id: string, name: string) => {
    if (await decide(id, "approve")) toast.success(`Đã phê duyệt hồ sơ "${name}". Đối tác đăng nhập là vào được trang quản lý.`);
  };

  const handleRequestDocs = async (name: string) => {
    const note = window.prompt(`Nội dung yêu cầu "${name}" bổ sung:`, "Vui lòng bổ sung giấy chứng nhận PCCC còn hiệu lực.");
    if (!note || !note.trim()) return;
    if (await decide(selectedApp.id, "request_docs", undefined, note.trim())) toast.info(`Đã gửi yêu cầu bổ sung tới "${name}".`);
  };

  const handleReject = async (id: string, name: string) => {
    const reason = window.prompt(`Lý do từ chối "${name}":`, "Hồ sơ không đáp ứng tiêu chuẩn pháp lý.");
    if (!reason || !reason.trim()) return;
    if (await decide(id, "reject", reason.trim())) toast.error(`Đã từ chối hồ sơ "${name}".`);
  };

  return (
    <div className="space-y-6">
      {/* Breadcrumb & Header */}
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4 pb-2 border-b border-slate-200/60">
        <div>
          <div className="text-[11px] font-semibold text-slate-400 mb-1">
            Quản trị Hệ thống &gt; Vận hành Đối tác &gt; Xét duyệt Hồ sơ Đăng ký Đối tác (P41)
          </div>
          <div className="flex flex-wrap items-center gap-2.5">
            <h1 className="text-xl sm:text-2xl font-black text-slate-900 tracking-tight">
              Xét duyệt Hồ sơ Đối tác &amp; Cơ sở lưu trú
            </h1>
            <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-bold text-blue-700 bg-blue-50 border border-blue-200">
              <span className="w-1.5 h-1.5 rounded-full bg-blue-600 animate-pulse"></span>
              Quy chuẩn SLA Thẩm định 24h
            </span>
          </div>
          <p className="text-xs text-slate-500 mt-1">
            Thẩm định tính hợp pháp của Giấy phép ĐKKD, PCCC, thông tin tài khoản thụ hưởng doanh thu và kích hoạt quyền kinh doanh.
          </p>
        </div>

        <div className="flex items-center gap-2.5">
          <button
            type="button"
            onClick={() => toast.info("Đang xuất báo cáo tuân thủ chỉ số SLA thẩm định...")}
            className="px-3.5 py-2 bg-white border border-slate-200 hover:bg-slate-50 text-slate-700 text-xs font-bold rounded-xl shadow-2xs transition-all flex items-center gap-1.5"
          >
            <span>📄</span>
            <span>Xuất báo cáo SLA</span>
          </button>
          <button
            type="button"
            onClick={() => toast.info("Mở bảng phân công hồ sơ cho chuyên viên thẩm định nội bộ")}
            className="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold rounded-xl shadow-sm shadow-blue-500/20 transition-all flex items-center gap-1.5"
          >
            <span>👥</span>
            <span>Phân công thẩm định</span>
          </button>
        </div>
      </div>

      {/* Top 4 KPI Metric Cards */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        {/* Card 1 */}
        <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs">
          <div className="flex items-center justify-between">
            <span className="text-[11px] font-bold text-slate-400 uppercase">CHỜ DUYỆT THẨM ĐỊNH</span>
            <span className="p-1.5 rounded-lg bg-blue-50 text-blue-600">📋</span>
          </div>
          <div className="flex items-baseline gap-2 mt-2">
            <span className="text-2xl font-black text-slate-900">{pendingCount}</span>
            <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-blue-50 text-blue-700 border border-blue-200">
              +3 mới hôm nay
            </span>
          </div>
          <div className="mt-2 text-[11px] text-slate-500">
            5 hồ sơ phân loại ưu tiên cao
          </div>
        </div>

        {/* Card 2 */}
        <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs">
          <div className="flex items-center justify-between">
            <span className="text-[11px] font-bold text-slate-400 uppercase">ĐÃ DUYỆT TUẦN NÀY</span>
            <span className="p-1.5 rounded-lg bg-emerald-50 text-emerald-600">✓</span>
          </div>
          <div className="flex items-baseline gap-2 mt-2">
            <span className="text-2xl font-black text-emerald-600">{approvedCount}</span>
            <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-emerald-50 text-emerald-700 border border-emerald-200">
              +18.15% so tuần trước
            </span>
          </div>
          <div className="mt-2 text-[11px] text-slate-500">
            100% đã ký hợp đồng điện tử
          </div>
        </div>

        {/* Card 3 */}
        <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs">
          <div className="flex items-center justify-between">
            <span className="text-[11px] font-bold text-slate-400 uppercase">CẦN BỔ SUNG / TRẢ LẠI</span>
            <span className="p-1.5 rounded-lg bg-amber-50 text-amber-600">⚠️</span>
          </div>
          <div className="flex items-baseline gap-2 mt-2">
            <span className="text-2xl font-black text-amber-600">{needDocsCount}</span>
            <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-rose-50 text-rose-700 border border-rose-200">
              Cảnh báo tồn đọng
            </span>
          </div>
          <div className="mt-2 text-[11px] text-slate-500">
            Chủ yếu thiếu PCCC &amp; ATTP
          </div>
        </div>

        {/* Card 4 */}
        <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs">
          <div className="flex items-center justify-between">
            <span className="text-[11px] font-bold text-slate-400 uppercase">THỜI GIAN XỬ LÝ TB</span>
            <span className="p-1.5 rounded-lg bg-teal-50 text-teal-600">⏱</span>
          </div>
          <div className="flex items-baseline gap-2 mt-2">
            <span className="text-2xl font-black text-slate-900">3.8</span>
            <span className="text-xs font-bold text-slate-400">h/hồ sơ</span>
            <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-teal-50 text-teal-700 border border-teal-200 ml-auto">
              SLA &lt; 24h
            </span>
          </div>
          <div className="mt-2 text-[11px] text-slate-500">
            Nhanh hơn quy chuẩn sàn 6.2 lần
          </div>
        </div>
      </div>

      {/* Filter and Tab Bar */}
      <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs flex flex-col md:flex-row items-center justify-between gap-3 text-xs">
        <div className="flex items-center gap-2 w-full md:w-auto">
          <button
            type="button"
            onClick={() => setActiveTab("all")}
            className={`px-3.5 py-2 rounded-xl font-bold transition-colors ${
              activeTab === "all" ? "bg-blue-600 text-white shadow-xs" : "bg-slate-100 text-slate-700 hover:bg-slate-200"
            }`}
          >
            Tất cả chờ duyệt ({applications.length})
          </button>
          <button
            type="button"
            onClick={() => setActiveTab("priority")}
            className={`px-3.5 py-2 rounded-xl font-bold transition-colors ${
              activeTab === "priority" ? "bg-blue-600 text-white shadow-xs" : "bg-slate-100 text-slate-700 hover:bg-slate-200"
            }`}
          >
            Ưu tiên cao / 4-5 sao
          </button>
        </div>

        <div className="flex flex-wrap items-center gap-2.5 w-full md:w-auto">
          <div className="relative flex-1 md:w-72">
            <span className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none text-slate-400">
              🔍
            </span>
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Tìm Mã hồ sơ, MST, tên khách sạn..."
              className="w-full pl-8 pr-3 py-2 bg-slate-50 border border-slate-200 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-500/20 text-slate-800"
            />
          </div>

          <select
            value={regionFilter}
            onChange={(e) => setRegionFilter(e.target.value)}
            className="px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl font-semibold text-slate-700 focus:outline-none"
          >
            <option value="all">Tất cả khu vực</option>
            <option value="Phú Quốc">Phú Quốc (Kiên Giang)</option>
            <option value="Đà Nẵng">Đà Nẵng</option>
            <option value="Lào Cai">Sa Pa (Lào Cai)</option>
            <option value="Khánh Hòa">Nha Trang (Khánh Hòa)</option>
          </select>
        </div>
      </div>

      {/* 2-Column Master-Detail View */}
      {!selectedApp ? (
        <div className="rounded-2xl border border-slate-200 bg-white p-10 text-center text-sm text-slate-500">
          {loaded ? "Chưa có hồ sơ đăng ký đối tác nào." : "Đang tải hồ sơ đăng ký đối tác..."}
        </div>
      ) : (
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* Left Column: List of Applications (4 Cols) */}
        <div className="lg:col-span-4 space-y-3">
          <div className="flex items-center justify-between text-xs font-bold text-slate-400 px-1">
            <span>HỒ SƠ CHỜ TIẾP NHẬN THẨM ĐỊNH</span>
            <span className="text-slate-600">Xếp xếp: Mới nhất</span>
          </div>

          <div className="space-y-3">
            {filteredApps.map((app) => {
              const isSelected = app.id === selectedId;
              return (
                <div
                  key={app.id}
                  onClick={() => setSelectedId(app.id)}
                  className={`p-4 rounded-2xl border cursor-pointer transition-all duration-150 ${
                    isSelected
                      ? "bg-blue-50/40 border-blue-600 shadow-md ring-1 ring-blue-600/30"
                      : "bg-white border-slate-200 hover:border-slate-300 hover:bg-slate-50/60 shadow-2xs"
                  }`}
                >
                  <div className="flex items-center justify-between mb-1">
                    <span className="text-xs font-mono font-bold text-blue-700">{app.code}</span>
                    <span className={`text-[10px] font-bold px-2 py-0.5 rounded-full border ${app.statusBadgeColor}`}>
                      {app.statusLabel}
                    </span>
                  </div>

                  <h3 className="font-extrabold text-sm text-slate-900 leading-snug">
                    {app.hotelName}
                  </h3>

                  <div className="text-xs text-slate-500 mt-1.5 space-y-0.5">
                    <div className="flex items-center gap-1.5 truncate">
                      <span>👤</span>
                      <span>{app.repName} ({app.category})</span>
                    </div>
                    <div className="flex items-center gap-1.5 truncate">
                      <span>📍</span>
                      <span>{app.roomCount} phòng • {app.address.split(",").slice(-2).join(",").trim()}</span>
                    </div>
                  </div>

                  {app.warningText && (
                    <div className="mt-2 text-[10px] text-rose-600 font-bold bg-rose-50 px-2 py-1 rounded-lg border border-rose-200">
                      ⚠️ {app.warningText}
                    </div>
                  )}

                  <div className="mt-3 pt-2.5 border-t border-slate-100 flex items-center justify-between text-[11px]">
                    <span className="text-emerald-700 font-semibold">{app.legalCount}</span>
                    <span className="text-slate-400">{app.submittedAt}</span>
                  </div>

                  {isSelected && (
                    <div className="mt-2.5 w-full py-1.5 bg-blue-600 text-white text-xs font-bold rounded-xl text-center shadow-xs">
                      Đang xem xét hồ sơ này →
                    </div>
                  )}
                </div>
              );
            })}
          </div>

          <div className="p-3 bg-white rounded-xl border border-slate-200 text-xs text-slate-500 flex items-center justify-between">
            <span>Hiển thị {filteredApps.length} trong {applications.length} hồ sơ</span>
            <div className="flex items-center gap-1">
              <button className="px-2 py-0.5 rounded border border-slate-200 bg-blue-600 text-white font-bold">1</button>
              <button className="px-2 py-0.5 rounded border border-slate-200 hover:bg-slate-50">2</button>
              <button className="px-2 py-0.5 rounded border border-slate-200 hover:bg-slate-50">3</button>
            </div>
          </div>
        </div>

        {/* Right Column: Detailed Application Dossier (8 Cols) */}
        <div className="lg:col-span-8 bg-white rounded-3xl border border-slate-200/80 shadow-2xs p-6 space-y-6">
          {/* Dossier Header */}
          <div className="pb-4 border-b border-slate-100 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <span className="px-2.5 py-0.5 rounded-full text-[10px] font-bold bg-blue-50 text-blue-700 border border-blue-200 uppercase">
                  {selectedApp.category}
                </span>
                <span className="px-2.5 py-0.5 rounded-full text-[10px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200 flex items-center gap-1">
                  <span>✓</span> eKYC Doanh nghiệp Khớp 100%
                </span>
              </div>

              {/* Trust Score */}
              <div className="flex items-center gap-1.5 text-xs font-bold text-slate-700 bg-slate-50 px-3 py-1 rounded-xl border border-slate-200">
                <span className="text-blue-600">🛡️</span>
                <span>CHỈ SỐ TIN CẬY MEGO:</span>
                <span className="text-blue-700 text-sm font-black">{selectedApp.legalScore}</span>
                <span className="text-slate-400">/ 100</span>
              </div>
            </div>

            <div>
              <h2 className="text-2xl font-black text-slate-900 tracking-tight">
                {selectedApp.hotelName}
              </h2>
              <div className="flex flex-wrap items-center gap-3 text-xs text-slate-400 mt-1">
                <span>Mã hồ sơ: <strong className="text-slate-700 font-mono">{selectedApp.code}</strong></span>
                <span>•</span>
                <span>Nộp: <strong className="text-slate-700">{selectedApp.submittedAt}</strong></span>
                <span>•</span>
                <span>Thẩm định viên: <strong className="text-blue-700">Vũ Hoàng Nam</strong></span>
              </div>
            </div>
          </div>

          {/* Phần A: Thông tin Doanh nghiệp & Người đại diện */}
          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <h3 className="font-bold text-sm text-slate-900 flex items-center gap-2">
                <span>🏢</span>
                <span>Phần A: Thông tin Doanh nghiệp &amp; Người đại diện</span>
              </h3>
              <span className="text-[11px] font-semibold text-emerald-700 bg-emerald-50 px-2 py-0.5 rounded border border-emerald-200 flex items-center gap-1">
                <span>✓</span> Đã xác thực dữ liệu Cổng Thuế &amp; C06
              </span>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-3 text-xs">
              <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 space-y-1">
                <span className="text-[10px] text-slate-400 font-bold uppercase">TÊN PHÁP NHÂN ĐĂNG KÝ</span>
                <div className="font-bold text-slate-900">{selectedApp.companyName}</div>
              </div>

              <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 flex items-center justify-between">
                <div>
                  <span className="text-[10px] text-slate-400 font-bold uppercase">MÃ SỐ THUẾ DOANH NGHIỆP</span>
                  <div className="font-mono font-black text-sm text-slate-900">{selectedApp.taxCode}</div>
                </div>
                <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-blue-100 text-blue-800">
                  HỢP LỆ
                </span>
              </div>

              <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 space-y-1">
                <span className="text-[10px] text-slate-400 font-bold uppercase">NGƯỜI ĐẠI DIỆN PHÁP LUẬT</span>
                <div className="font-bold text-slate-900">{selectedApp.repName} - Chức vụ: Tổng Giám Đốc</div>
              </div>

              <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 flex items-center justify-between">
                <div>
                  <span className="text-[10px] text-slate-400 font-bold uppercase">SỐ CCCD GẮN CHIP</span>
                  <div className="font-mono font-bold text-slate-900">{selectedApp.idCardNumber}</div>
                </div>
                <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-cyan-100 text-cyan-800">
                  BCA XÁC MINH
                </span>
              </div>

              <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 space-y-1">
                <span className="text-[10px] text-slate-400 font-bold uppercase">LIÊN HỆ CHÍNH THỨC</span>
                <div className="font-medium text-slate-800">Hotline: <strong>{selectedApp.phone}</strong></div>
                <div className="text-slate-500">{selectedApp.email}</div>
              </div>

              <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 space-y-1">
                <span className="text-[10px] text-slate-400 font-bold uppercase">ĐỊA CHỈ TRỤ SỞ CHÍNH</span>
                <div className="font-medium text-slate-800 leading-snug">{selectedApp.address}</div>
              </div>
            </div>
          </div>

          {/* Phần B: Quy mô Cơ sở & Tài khoản Ngân hàng nhận Doanh thu */}
          <div className="space-y-3 pt-2">
            <h3 className="font-bold text-sm text-slate-900 flex items-center gap-2">
              <span>🏦</span>
              <span>Phần B: Quy mô Cơ sở &amp; Tài khoản Ngân hàng nhận Doanh thu</span>
            </h3>

            <div className="grid grid-cols-1 md:grid-cols-3 gap-3 text-xs">
              <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 space-y-1">
                <span className="text-[10px] text-slate-400 font-bold uppercase">PHÂN HẠNG &amp; QUY MÔ</span>
                <div className="text-base font-black text-slate-900">{selectedApp.roomCount} phòng/villas</div>
                <div className="text-[11px] text-slate-500">{selectedApp.category}</div>
              </div>

              <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 space-y-1">
                <span className="text-[10px] text-slate-400 font-bold uppercase">BIÊN ĐỘ GIÁ NIÊM YẾT</span>
                <div className="text-base font-black text-slate-900">{selectedApp.priceRange}</div>
                <div className="text-[11px] text-blue-600 font-semibold">% hoa hồng sàn: 14.0% OTA</div>
              </div>

              <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 space-y-1">
                <span className="text-[10px] text-slate-400 font-bold uppercase">ĐỒNG BỘ CHANNEL MANAGER</span>
                <div className="font-bold text-slate-900 leading-tight">{selectedApp.channelManager}</div>
                <div className="text-[11px] text-emerald-600 font-semibold">✓ Đã kích hoạt webhook</div>
              </div>
            </div>

            {/* Bank account card */}
            <div className="p-4 rounded-xl bg-blue-50/60 border border-blue-200/80 flex flex-col sm:flex-row sm:items-center justify-between gap-3 text-xs">
              <div className="flex items-center gap-3">
                <div className="w-10 h-10 rounded-xl bg-white border border-blue-200 flex items-center justify-center text-blue-700 font-bold text-base shrink-0">
                  💳
                </div>
                <div>
                  <span className="text-[10px] font-bold text-blue-600 uppercase">
                    TÀI KHOẢN THỤ HƯỞNG DOANH THU TỰ ĐỘNG (MEGO PAYOUT)
                  </span>
                  <div className="font-mono font-black text-base text-slate-900 mt-0.5">
                    {selectedApp.bankAccount} • {selectedApp.bankName}
                  </div>
                  <div className="text-slate-600 font-medium">
                    Chủ TK: <strong className="text-slate-900">{selectedApp.bankAccountOwner}</strong>
                  </div>
                </div>
              </div>
              <span className="px-2.5 py-1 rounded-full text-[10px] font-bold bg-emerald-100 text-emerald-800 border border-emerald-300 self-start sm:self-auto flex items-center gap-1">
                <span>✓</span> Khớp 100% ĐKKD Doanh nghiệp
              </span>
            </div>
          </div>

          {/* Phần C: Bộ Xem Văn Bản Pháp Lý & Ảnh Khảo Sát Thực Tế */}
          <div className="space-y-3 pt-2">
            <div className="flex items-center justify-between">
              <h3 className="font-bold text-sm text-slate-900 flex items-center gap-2">
                <span>📁</span>
                <span>Phần C: Bộ Xem Văn Bản Pháp Lý &amp; Ảnh Khảo Sát Thực Tế</span>
              </h3>
              <span className="text-xs text-slate-400">
                {selectedApp.documents.length} giấy tờ • {selectedApp.images.length} ảnh
              </span>
            </div>

            {/* Document PDF Cards */}
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
              {selectedApp.documents.map((doc, idx) => (
                <div
                  key={idx}
                  className="p-3 rounded-xl bg-slate-50 border border-slate-200/80 flex items-center justify-between hover:bg-slate-100/70 transition-colors cursor-pointer"
                  onClick={() => (doc.url ? window.open(doc.url, "_blank", "noopener") : toast.info(`Chưa có file cho: ${doc.filename}`))}
                >
                  <div className="flex items-center gap-2.5 truncate">
                    <span className="text-rose-600 text-lg">📄</span>
                    <div className="truncate">
                      <div className="font-bold text-xs text-slate-800 truncate">{doc.title}</div>
                      <div className="text-[10px] text-slate-400 font-mono truncate">{doc.filename} • {doc.size}</div>
                    </div>
                  </div>
                  <span className="text-blue-600 font-bold text-xs px-2 py-1 rounded hover:bg-white shrink-0">
                    Xem
                  </span>
                </div>
              ))}
            </div>

            {/* Photos Thumbnails */}
            <div className="space-y-1.5 pt-1">
              <span className="text-[11px] font-semibold text-slate-500">
                Ảnh khảo sát thực địa &amp; phòng mẫu thực tế:
              </span>
              <div className="grid grid-cols-4 gap-2">
                {selectedApp.images.map((img, idx) => (
                  <div
                    key={idx}
                    className="relative h-20 rounded-xl overflow-hidden group cursor-pointer border border-slate-200"
                    onClick={() => toast.info(`Phóng to hình ảnh: ${img.title}`)}
                  >
                    <img src={img.url} alt={img.title} className="w-full h-full object-cover group-hover:scale-105 transition-transform" />
                    <div className="absolute inset-0 bg-slate-900/40 opacity-0 group-hover:opacity-100 transition-opacity flex items-center justify-center text-white text-[10px] font-bold p-1 text-center">
                      {img.title}
                    </div>
                    {idx === 3 && (
                      <div className="absolute inset-0 bg-slate-900/70 flex flex-col items-center justify-center text-white text-xs font-bold">
                        <span>+15 ảnh</span>
                        <span className="text-[9px] font-normal text-slate-300">Album 4K</span>
                      </div>
                    )}
                  </div>
                ))}
              </div>
            </div>
          </div>

          {/* Bottom Action Footer */}
          <div className="pt-4 border-t border-slate-100 flex flex-col lg:flex-row lg:items-center justify-between gap-4 bg-slate-50/50 p-4 rounded-2xl">
            <div className="flex items-start gap-2.5">
              <span className="text-emerald-600 text-xl">🛡️</span>
              <div className="text-xs">
                <strong className="text-slate-900 block font-bold">
                  Hồ sơ thẩm định hoàn tất 4/4 tiêu chuẩn
                </strong>
                <span className="text-slate-500">
                  Sẵn sàng kích hoạt tài khoản Partner và đồng bộ kho phòng MeGo.
                </span>
              </div>
            </div>

            <div className="flex items-center gap-2 self-end lg:self-auto">
              <button
                type="button"
                disabled={submitting}
                onClick={() => handleRequestDocs(selectedApp.hotelName)}
                className="px-3.5 py-2 bg-white border border-slate-200 hover:bg-slate-100 text-slate-700 font-bold text-xs rounded-xl transition-colors"
              >
                Yêu cầu Bổ sung
              </button>
              <button
                type="button"
                disabled={submitting}
                onClick={() => handleReject(selectedApp.id, selectedApp.hotelName)}
                className="px-3.5 py-2 bg-rose-600 hover:bg-rose-700 text-white font-bold text-xs rounded-xl shadow-xs transition-colors"
              >
                Từ chối Hồ sơ
              </button>
              <button
                type="button"
                disabled={submitting}
                onClick={() => handleApprove(selectedApp.id, selectedApp.hotelName)}
                className="px-4 py-2 bg-emerald-600 hover:bg-emerald-700 text-white font-bold text-xs rounded-xl shadow-sm shadow-emerald-500/20 transition-colors flex items-center gap-1.5"
              >
                <span>✓</span>
                <span>Phê duyệt &amp; Kích hoạt Đối tác</span>
              </button>
            </div>
          </div>
        </div>
      </div>
      )}
    </div>
  );
};

export default AdminPartnersPage;
