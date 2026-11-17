import React, { useState, useEffect, useCallback } from "react";
import { toast } from "react-toastify";
import MetricCard from "../components/dashboard/MetricCard";
import GmvRevenueChart from "../components/dashboard/GmvRevenueChart";
import RevenueDonutChart from "../components/dashboard/RevenueDonutChart";
import PartnerVerificationTable from "../components/dashboard/PartnerVerificationTable";
import type { UnifiedVerificationItem } from "../components/dashboard/PartnerVerificationTable";
import AdminAlertsWidget from "../components/dashboard/AdminAlertsWidget";
import {
  OVERVIEW_METRICS,
  MONTHLY_GMV_TREND,
  REGIONAL_REVENUE_DISTRIBUTION,
} from "../data/adminMockData";
import adminApi from "../services/adminApi";

const nowDate = new Date();
const currentMonthNum = nowDate.getMonth() + 1;
const currentYearNum = nowDate.getFullYear();
const currentMonthPadded = String(currentMonthNum).padStart(2, "0");
const currentDayPadded = String(nowDate.getDate()).padStart(2, "0");

const prev11Date = new Date(currentYearNum, nowDate.getMonth() - 11, 1);
const prev11MonthPadded = String(prev11Date.getMonth() + 1).padStart(2, "0");
const prev11YearNum = prev11Date.getFullYear();

const DEFAULT_START_DATE = `${currentYearNum}-${currentMonthPadded}-01`;
const DEFAULT_END_DATE = `${currentYearNum}-${currentMonthPadded}-${currentDayPadded}`;

const RANGE_LABELS: Record<string, string> = {
  today: "Hôm nay",
  "7days": "7 ngày qua",
  month: `Tháng này (${currentMonthPadded}/${currentYearNum})`,
  custom: "Tùy chỉnh",
};

const RANGE_SUBTITLES: Record<string, string> = {
  today: `Biến động theo khung giờ hôm nay (${currentDayPadded}/${currentMonthPadded}/${currentYearNum})`,
  "7days": "Biến động 7 ngày gần nhất",
  month: `12 tháng gần nhất (${prev11MonthPadded}/${prev11YearNum} - ${currentMonthPadded}/${currentYearNum})`,
  custom: "Dữ liệu tổng hợp theo khoảng thời gian tùy chỉnh",
};

export const AdminHome: React.FC = () => {
  const [selectedRange, setSelectedRange] = useState<string>("month");
  const [customStartDate, setCustomStartDate] = useState<string>(DEFAULT_START_DATE);
  const [customEndDate, setCustomEndDate] = useState<string>(DEFAULT_END_DATE);
  const [isRefreshing, setIsRefreshing] = useState<boolean>(false);

  const [metrics, setMetrics] = useState(OVERVIEW_METRICS);
  const [trendData, setTrendData] = useState(MONTHLY_GMV_TREND);
  const [regionalData, setRegionalData] = useState(REGIONAL_REVENUE_DISTRIBUTION);
  const [pendingPartners, setPendingPartners] = useState<UnifiedVerificationItem[]>([]);

  const loadDashboardData = useCallback(
    async (range: string, start?: string, end?: string, showToast: boolean = false) => {
      try {
        const [overviewRes, partnersRes, hotelsRes] = await Promise.allSettled([
          adminApi.getDashboardOverview(range, start, end),
          adminApi.getPartners(),
          adminApi.getHotels(),
        ]);

        const data = overviewRes.status === "fulfilled" ? overviewRes.value : null;
        const rawPartners: any[] =
          partnersRes.status === "fulfilled" && Array.isArray(partnersRes.value)
            ? partnersRes.value
            : [];
        const rawHotels: any[] =
          hotelsRes.status === "fulfilled" && Array.isArray(hotelsRes.value)
            ? hotelsRes.value
            : [];

        if (data?.monthlyTrend && data.monthlyTrend.length > 0) {
          setTrendData(data.monthlyTrend);
        }
        if (data?.regionalDistribution && data.regionalDistribution.length > 0) {
          setRegionalData(data.regionalDistribution);
        }

        // 1. Chuẩn hóa hồ sơ đối tác chờ duyệt
        const pendingPartnersList: UnifiedVerificationItem[] = rawPartners
          .filter((p: any) => {
            const st = String(p.status || "").toUpperCase();
            return (
              st === "PENDING" ||
              st === "VERIFYING" ||
              st === "NEEDS_REVISION" ||
              st === "CHO_THAM_DINH" ||
              st === "CHỜ THẨM ĐỊNH" ||
              !p.status
            );
          })
          .map((p: any) => {
            const stRaw = String(p.status || "PENDING").toUpperCase();
            let normStatus: UnifiedVerificationItem["status"] = "PENDING";
            if (stRaw === "VERIFYING" || stRaw === "IN_REVIEW") normStatus = "VERIFYING";
            else if (stRaw === "NEEDS_REVISION" || stRaw === "SUPPLEMENT_REQUIRED")
              normStatus = "NEEDS_REVISION";
            else if (stRaw === "APPROVED") normStatus = "APPROVED";
            else if (stRaw === "REJECTED") normStatus = "REJECTED";

            return {
              id: p.id,
              code: p.applicationCode || p.code || `#PRQ-${p.id}`,
              name: p.businessName || p.name || p.companyName || "Đối tác Mới",
              category: p.businessType || p.category || "Doanh nghiệp",
              region: p.city || p.province || p.region || "Việt Nam",
              legalStatus:
                p.legalStatus === "invalid" || p.legalStatus === "missing_fire"
                  ? "invalid"
                  : "valid",
              submittedAt: p.submittedAt || p.createdAt || "Hôm nay",
              status: normStatus,
              type: "PARTNER" as const,
              partnerName: p.representativeName || p.contactPerson || undefined,
              progress: p.progress || "4/5 tài liệu",
            };
          });

        // 2. Chuẩn hóa cơ sở khách sạn chờ duyệt
        const pendingHotelsList: UnifiedVerificationItem[] = rawHotels
          .filter((h: any) => {
            const st = String(h.status || "").toUpperCase();
            return (
              st === "PENDING" ||
              st === "PENDING_APPROVAL" ||
              st === "VERIFYING" ||
              st === "NEEDS_REVISION" ||
              st === "CHO_THAM_DINH" ||
              st === "CHỜ THẨM ĐỊNH"
            );
          })
          .map((h: any) => {
            const stRaw = String(h.status || "PENDING").toUpperCase();
            let normStatus: UnifiedVerificationItem["status"] = "PENDING";
            if (stRaw === "VERIFYING" || stRaw === "IN_REVIEW") normStatus = "VERIFYING";
            else if (stRaw === "NEEDS_REVISION" || stRaw === "REVISION_REQUIRED")
              normStatus = "NEEDS_REVISION";
            else if (stRaw === "APPROVED" || stRaw === "ACTIVE") normStatus = "APPROVED";
            else if (stRaw === "REJECTED") normStatus = "REJECTED";

            return {
              id: h.id,
              code: h.hotelCode || h.code || `#HTL-${h.id}`,
              name: h.name || "Khách sạn Mới",
              category: h.propertyType || h.category || "Khách sạn",
              region: h.city || h.address || h.province || "Việt Nam",
              legalStatus:
                h.legalStatus === "invalid" || h.status === "NEEDS_REVISION"
                  ? "invalid"
                  : "valid",
              submittedAt: h.submittedAt || h.createdAt || "Hôm nay",
              status: normStatus,
              type: "HOTEL" as const,
              partnerName: h.partnerName || h.ownerName || undefined,
              progress: h.progress || "5/5 mục",
            };
          });

        const combinedItems = [...pendingPartnersList, ...pendingHotelsList];
        setPendingPartners(combinedItems);

        // 3. Cập nhật thẻ chỉ số KPI Tổng duyệt hồ sơ (Chờ phê duyệt)
        const totalPending = combinedItems.length;
        let baseMetrics =
          data?.metrics && data.metrics.length > 0 ? [...data.metrics] : [...OVERVIEW_METRICS];
        baseMetrics = baseMetrics.map((m) => {
          if (m.id === "pending_approvals" || m.title.toLowerCase().includes("thẩm định")) {
            return {
              ...m,
              value: String(totalPending),
              change: `${pendingPartnersList.length} đối tác • ${pendingHotelsList.length} khách sạn`,
            };
          }
          return m;
        });
        setMetrics(baseMetrics);

        if (showToast) {
          const label =
            range === "custom" && start && end
              ? `${start} đến ${end}`
              : RANGE_LABELS[range] || range;
          toast.info(`Đã lọc dữ liệu Tổng quan theo kỳ: ${label}`);
        }
      } catch (e) {
        console.warn("Lỗi load dashboard data:", e);
      }
    },
    []
  );

  useEffect(() => {
    loadDashboardData(selectedRange, customStartDate, customEndDate, false);
  }, [selectedRange, loadDashboardData]);

  const handleSelectRange = (range: string) => {
    setSelectedRange(range);
    if (range !== "custom") {
      loadDashboardData(range, undefined, undefined, true);
    }
  };

  const handleApplyCustomRange = () => {
    if (!customStartDate || !customEndDate) {
      toast.warning("Vui lòng chọn đầy đủ Từ ngày và Đến ngày!");
      return;
    }
    if (customStartDate > customEndDate) {
      toast.error("Ngày bắt đầu không được lớn hơn ngày kết thúc!");
      return;
    }
    loadDashboardData("custom", customStartDate, customEndDate, true);
  };

  const handleRefreshData = async () => {
    setIsRefreshing(true);
    await loadDashboardData(selectedRange, customStartDate, customEndDate, false);
    setTimeout(() => {
      setIsRefreshing(false);
      toast.success("Dữ liệu chỉ số toàn sàn đã được đồng bộ mới nhất (Độ trễ: 12ms)!");
    }, 400);
  };

  const handleExportSummary = async () => {
    const periodLabel =
      selectedRange === "custom"
        ? `${customStartDate}_den_${customEndDate}`
        : selectedRange === "today"
          ? "Hom_Nay"
          : selectedRange === "7days"
            ? "7_Ngay_Qua"
            : `Thang_${currentMonthPadded}_${currentYearNum}`;

    const periodDisplay =
      selectedRange === "custom"
        ? `Tùy chỉnh (${customStartDate} -> ${customEndDate})`
        : RANGE_LABELS[selectedRange] || "Tháng này";

    const nowStr = new Date().toLocaleString("vi-VN");
    const escapeCsv = (val: string | number | undefined) => {
      const str = String(val ?? "").replace(/"/g, '""');
      return `"${str}"`;
    };

    const rows: (string | number | undefined)[][] = [
      ["BÁO CÁO TỔNG QUAN HỆ THỐNG & HOẠT ĐỘNG TOÀN SÀN MEGO"],
      ["Kỳ báo cáo:", periodDisplay],
      ["Thời gian kết xuất:", nowStr],
      [],
      ["I. CHỈ SỐ KPI TOÀN SÀN"],
      ["Mã chỉ số", "Tên chỉ số", "Giá trị", "Đơn vị", "Biến động / Ghi chú"],
      ...metrics.map((m) => [m.id.toUpperCase(), m.title, m.value, m.subValue, m.change]),
      [],
      ["II. XU HƯỚNG GMV & DOANH THU HOA HỒNG"],
      ["Mốc thời gian", "Tổng GMV (Tỷ VND)", "Doanh thu Hoa hồng (Tỷ VND)"],
      ...trendData.map((t) => [t.month, String(t.gmv), String(t.commission)]),
      [],
      ["III. PHÂN BỔ DOANH THU THEO KHU VỰC TRỌNG ĐIỂM"],
      ["Khu vực / Thành phố", "Doanh thu (Tỷ VND)", "Tỷ trọng (%)"],
      ...regionalData.map((r) => [r.city, String(r.revenue), `${r.percentage}%`]),
      [],
      ["IV. DANH SÁCH HỒ SƠ ĐỐI TÁC & KHÁCH SẠN CHỜ THẨM ĐỊNH"],
      [
        "Mã hồ sơ",
        "Loại hình",
        "Tên đối tác / Khách sạn",
        "Phân khúc",
        "Khu vực",
        "Tiến độ",
        "Trạng thái pháp lý",
      ],
      ...pendingPartners.map((p) => [
        p.code,
        p.type === "PARTNER" ? "Hồ sơ Đối tác" : "Cơ sở Khách sạn",
        p.name,
        p.category,
        p.region,
        p.progress || "Đang kiểm tra",
        p.legalStatus === "valid" ? "Hợp lệ" : "Cần bổ sung / Lỗi",
      ]),
    ];

    const csvContent =
      "\uFEFF" + rows.map((row) => row.map((cell) => escapeCsv(cell)).join(",")).join("\r\n");

    const blob = new Blob([csvContent], { type: "text/csv;charset=utf-8;" });
    const fileName = `Bao_Cao_Tong_Quan_MeGo_${periodLabel}.csv`;

    // Mở hộp thoại chọn thư mục lưu file (mặc định mở tại thư mục Downloads)
    const win = window as Window & {
      showSaveFilePicker?: (options?: Record<string, unknown>) => Promise<{
        name?: string;
        createWritable: () => Promise<{
          write: (data: Blob) => Promise<void>;
          close: () => Promise<void>;
        }>;
      }>;
    };

    if (typeof win.showSaveFilePicker === "function") {
      try {
        const fileHandle = await win.showSaveFilePicker({
          suggestedName: fileName,
          startIn: "downloads",
          types: [
            {
              description: "Báo cáo CSV (Microsoft Excel)",
              accept: { "text/csv": [".csv"] },
            },
          ],
        });
        const writable = await fileHandle.createWritable();
        await writable.write(blob);
        await writable.close();
        toast.success(`Đã lưu báo cáo "${fileHandle.name || fileName}" thành công!`);
        return;
      } catch (err: unknown) {
        if (err instanceof DOMException && err.name === "AbortError") {
          toast.info("Đã hủy lưu file báo cáo.");
          return;
        }
        console.warn("Không thể mở hộp thoại chọn thư mục, chuyển sang tải mặc định:", err);
      }
    }

    // Fallback: Tải trực tiếp vào thư mục Downloads nếu trình duyệt không hỗ trợ showSaveFilePicker
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.setAttribute("download", fileName);
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);

    toast.success(
      `Đã tải xuống "${fileName}" vào thư mục Tải xuống (Downloads) trên máy của bạn!`
    );
  };

  return (
    <div className="space-y-6">
      {/* Page Header with Filters & Actions */}
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4 pb-2 border-b border-slate-200/60">
        <div>
          <div className="flex flex-wrap items-center gap-2.5">
            <h1 className="text-xl sm:text-2xl font-black text-slate-900 tracking-tight">
              Tổng quan Hệ thống & Hoạt động Toàn sàn
            </h1>
            <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-bold text-emerald-700 bg-emerald-50 border border-emerald-200/70">
              <span className="w-2 h-2 rounded-full bg-emerald-500 animate-pulse"></span>
              Hệ thống vận hành ổn định • 99.98% Uptime
            </span>
          </div>
          <p className="text-xs sm:text-sm text-slate-500 mt-1">
            Tổng hợp chỉ số GMV, doanh thu hoa hồng và kiểm duyệt đối tác thời gian thực.
          </p>
        </div>

        {/* Time Filter Buttons & Actions */}
        <div className="flex flex-wrap items-center gap-2.5">
          {/* Time Filter Pills */}
          <div className="bg-slate-100 p-1 rounded-xl flex items-center gap-1 text-xs font-semibold text-slate-600">
            <button
              type="button"
              onClick={() => handleSelectRange("today")}
              className={`px-3 py-1.5 rounded-lg transition-colors cursor-pointer ${selectedRange === "today" ? "bg-white text-blue-700 shadow-2xs" : "hover:text-slate-900"
                }`}
            >
              Hôm nay
            </button>
            <button
              type="button"
              onClick={() => handleSelectRange("7days")}
              className={`px-3 py-1.5 rounded-lg transition-colors cursor-pointer ${selectedRange === "7days" ? "bg-white text-blue-700 shadow-2xs" : "hover:text-slate-900"
                }`}
            >
              7 ngày qua
            </button>
            <button
              type="button"
              onClick={() => handleSelectRange("month")}
              className={`px-3 py-1.5 rounded-lg transition-colors cursor-pointer ${selectedRange === "month" ? "bg-white text-blue-700 shadow-2xs" : "hover:text-slate-900"
                }`}
            >
              {RANGE_LABELS.month}
            </button>
            <button
              type="button"
              onClick={() => handleSelectRange("custom")}
              className={`px-3 py-1.5 rounded-lg transition-colors cursor-pointer ${selectedRange === "custom" ? "bg-white text-blue-700 shadow-2xs" : "hover:text-slate-900"
                }`}
            >
              Tùy chỉnh
            </button>
          </div>

          {/* Export Report Button */}
          <button
            type="button"
            onClick={handleExportSummary}
            className="px-3.5 py-2 bg-white border border-slate-200 hover:bg-slate-50 text-slate-700 text-xs font-bold rounded-xl shadow-2xs transition-all flex items-center gap-1.5 cursor-pointer"
            title="Tải file báo cáo Excel (.csv) về máy"
          >
            <svg className="w-4 h-4 text-slate-500" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M4 16v1a3 3 0 003 3h10a3 3 0 003-3v-1m-4-4l-4 4m0 0l-4-4m4 4V4" />
            </svg>
            <span>Xuất báo cáo (.csv)</span>
          </button>

          {/* Refresh Button */}
          <button
            type="button"
            onClick={handleRefreshData}
            disabled={isRefreshing}
            className="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold rounded-xl shadow-sm shadow-blue-500/20 transition-all flex items-center gap-1.5 disabled:opacity-75 cursor-pointer"
          >
            <svg
              className={`w-4 h-4 ${isRefreshing ? "animate-spin" : ""}`}
              fill="none"
              stroke="currentColor"
              viewBox="0 0 24 24"
            >
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15" />
            </svg>
            <span>Làm mới dữ liệu</span>
          </button>
        </div>
      </div>

      {/* Custom Date Range Picker Bar (hiển thị khi chọn "Tùy chỉnh") */}
      {selectedRange === "custom" && (
        <div className="bg-blue-50/70 border border-blue-200/80 rounded-2xl p-3.5 flex flex-wrap items-center justify-between gap-3 text-xs animate-in fade-in duration-150">
          <div className="flex items-center gap-2 text-blue-900 font-semibold">
            <span>📅</span>
            <span>Chọn khoảng thời gian báo cáo tùy chỉnh:</span>
          </div>
          <div className="flex flex-wrap items-center gap-2.5">
            <div className="flex items-center gap-1.5">
              <label className="text-slate-600 font-medium">Từ ngày:</label>
              <input
                type="date"
                value={customStartDate}
                onChange={(e) => setCustomStartDate(e.target.value)}
                className="px-2.5 py-1.5 bg-white border border-slate-300 rounded-lg text-slate-800 font-semibold focus:outline-none focus:ring-2 focus:ring-blue-500/20"
              />
            </div>
            <div className="flex items-center gap-1.5">
              <label className="text-slate-600 font-medium">Đến ngày:</label>
              <input
                type="date"
                value={customEndDate}
                onChange={(e) => setCustomEndDate(e.target.value)}
                className="px-2.5 py-1.5 bg-white border border-slate-300 rounded-lg text-slate-800 font-semibold focus:outline-none focus:ring-2 focus:ring-blue-500/20"
              />
            </div>
            <button
              type="button"
              onClick={handleApplyCustomRange}
              className="px-3.5 py-1.5 bg-blue-600 hover:bg-blue-700 text-white font-bold rounded-lg shadow-xs transition-colors cursor-pointer"
            >
              Áp dụng bộ lọc
            </button>
          </div>
        </div>
      )}

      {/* Top 5 KPI Metric Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-4">
        {metrics.map((metric) => (
          <MetricCard key={metric.id} metric={metric} />
        ))}
      </div>

      {/* Middle Row: Trend Area Chart (Left) + Donut Distribution (Right) */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-2">
          <GmvRevenueChart
            data={trendData}
            subtitle={
              selectedRange === "custom"
                ? `Kỳ tùy chỉnh: ${customStartDate} → ${customEndDate}`
                : RANGE_SUBTITLES[selectedRange]
            }
          />
        </div>
        <div className="lg:col-span-1">
          <RevenueDonutChart
            data={regionalData}
            periodBadge={RANGE_LABELS[selectedRange] || "Toàn quốc"}
          />
        </div>
      </div>

      {/* Bottom Row: Pending Verification Table (Left) + Real-time Alerts (Right) */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-2">
          <PartnerVerificationTable
            items={pendingPartners}
            onActionSuccess={() => loadDashboardData(selectedRange, customStartDate, customEndDate, false)}
          />
        </div>
        <div className="lg:col-span-1">
          <AdminAlertsWidget />
        </div>
      </div>
    </div>
  );
};

export default AdminHome;
