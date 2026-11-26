import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { toast } from "react-toastify";
import ErrorOutlineOutlined from "@mui/icons-material/ErrorOutlineOutlined";
import RefreshOutlined from "@mui/icons-material/RefreshOutlined";
import DashboardHeader from "../components/dashboard/DashboardHeader";
import DemandSection from "../components/dashboard/DemandSection";
import { InsightsSkeleton } from "../components/dashboard/dashboardParts";
import KpiCards from "../components/dashboard/KpiCards";
import PerformanceSection from "../components/dashboard/PerformanceSection";
import QualitySection from "../components/dashboard/QualitySection";
import TodayBoard from "../components/dashboard/TodayBoard";
import RecentBookingsTable from "../components/dashboard/RecentBookingsTable";
import RevenueOccupancyChart from "../components/dashboard/RevenueOccupancyChart";
import RoomStatusCard from "../components/dashboard/RoomStatusCard";
import UrgentTasksBanner from "../components/dashboard/UrgentTasksBanner";
import HotelRequired from "../components/layout/HotelRequired";
import partnerApi from "../services/partnerApi";
import { PARTNER_USE_MOCK } from "../services/partnerHttp";
import type { HotelSummaryDto } from "../types/backend.types";
import type { DashboardPeriod, PartnerDashboardData, PartnerDashboardInsights } from "../types/partner.types";

interface DashboardState {
  requestKey: string;
  /** Kỳ của dữ liệu đang hiển thị, để nhãn KPI không đổi trước khi số liệu mới về */
  period: DashboardPeriod;
  data: PartnerDashboardData | null;
  error: string | null;
}

interface InsightsState {
  requestKey: string;
  data: PartnerDashboardInsights | null;
  failed: boolean;
}

const DashboardSkeleton = () => (
  <div className="animate-pulse space-y-5" aria-busy="true" aria-label="Đang tải dữ liệu tổng quan">
    <div className="h-28 rounded-3xl bg-white" />
    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
      {Array.from({ length: 4 }, (_, index) => <div key={index} className="h-40 rounded-3xl bg-white" />)}
    </div>
    <div className="grid grid-cols-1 gap-5 xl:grid-cols-[minmax(0,1fr)_340px]">
      <div className="h-96 rounded-3xl bg-white" />
      <div className="h-96 rounded-3xl bg-white" />
    </div>
  </div>
);

const PartnerDashboard = ({ hotel }: { hotel: HotelSummaryDto }) => {
  const navigate = useNavigate();
  const [period, setPeriod] = useState<DashboardPeriod>("THIS_MONTH");
  const [reloadCount, setReloadCount] = useState(0);
  const [state, setState] = useState<DashboardState>({ requestKey: "", period: "THIS_MONTH", data: null, error: null });
  const [insightsState, setInsightsState] = useState<InsightsState>({ requestKey: "", data: null, failed: false });
  const [syncedAt, setSyncedAt] = useState<string | null>(null);
  const [syncing, setSyncing] = useState(false);
  const [showUrgent, setShowUrgent] = useState(true);
  const requestKey = `${hotel.id}:${period}:${reloadCount}`;
  const loading = state.requestKey !== requestKey;

  useEffect(() => {
    document.title = "Tổng quan | MeGo Partner";
  }, []);

  useEffect(() => {
    let cancelled = false;
    partnerApi
      .getDashboard(hotel.id, period)
      .then((data) => { if (!cancelled) setState({ requestKey, period, data, error: null }); })
      .catch(() => { if (!cancelled) setState((previous) => ({ ...previous, requestKey, error: "Không thể tải dữ liệu tổng quan. Vui lòng kiểm tra kết nối và thử lại." })); });
    return () => { cancelled = true; };
  }, [hotel.id, period, requestKey]);

  // Số liệu điều hành tải riêng: lỗi ở đây không làm mất phần Tổng quan chính
  useEffect(() => {
    let cancelled = false;
    partnerApi
      .getDashboardInsights(hotel.id, period)
      .then((result) => { if (!cancelled) setInsightsState({ requestKey, data: result, failed: false }); })
      .catch(() => { if (!cancelled) setInsightsState((previous) => ({ ...previous, requestKey, failed: true })); });
    return () => { cancelled = true; };
  }, [hotel.id, period, requestKey]);

  const handleSync = async () => {
    setSyncing(true);
    try {
      setSyncedAt(await partnerApi.syncNow());
      toast.success("Đã đồng bộ giá và tồn phòng với tất cả kênh OTA.");
    } catch {
      toast.error("Đồng bộ thất bại. Vui lòng thử lại sau ít phút.");
    } finally {
      setSyncing(false);
    }
  };

  const { data, error } = state;
  const insights = insightsState.data;
  const insightsLoading = insightsState.requestKey !== requestKey;

  if (!data && error && !loading) {
    return (
      <div role="alert" className="mx-auto flex max-w-md flex-col items-center gap-3 rounded-3xl border border-red-100 bg-white p-10 text-center">
        <ErrorOutlineOutlined className="text-red-500" sx={{ fontSize: 40 }} />
        <p className="font-semibold text-slate-800">{error}</p>
        <button type="button" onClick={() => setReloadCount((count) => count + 1)} className="inline-flex items-center gap-1.5 rounded-xl bg-[#1677FF] px-4 py-2 text-sm font-semibold text-white">
          <RefreshOutlined sx={{ fontSize: 18 }} /> Thử lại
        </button>
      </div>
    );
  }

  if (!data) return <DashboardSkeleton />;

  const canViewRevenue = data.canViewRevenue !== false;

  return (
    <div className="space-y-5">
      <DashboardHeader
        hotelName={hotel.name}
        today={data.today}
        syncedAt={syncedAt ?? data.syncedAt}
        period={period}
        syncing={syncing}
        onPeriodChange={setPeriod}
        onSync={handleSync}
        onExport={() => navigate("/partner/revenue")}
      />

      {PARTNER_USE_MOCK && (
        <p className="rounded-xl border border-dashed border-slate-300 px-4 py-2 text-xs text-slate-500">
          Số liệu tính từ dữ liệu đặt phòng mẫu (mock), cùng nguồn với các màn Đặt phòng, Doanh thu và Đánh giá; tình trạng phòng lấy theo danh sách phòng vật lý.
        </p>
      )}

      {showUrgent && (
        <UrgentTasksBanner
          tasks={data.urgentTasks}
          onDismiss={() => setShowUrgent(false)}
        />
      )}

      {insights?.todayBoard && <TodayBoard board={insights.todayBoard} />}

      <div className={`transition-opacity ${loading ? "opacity-60" : ""}`} aria-busy={loading}>
        <KpiCards period={state.period} kpis={data.kpis} roomStatus={data.roomStatus} canViewRevenue={canViewRevenue} />
      </div>

      <div className="grid grid-cols-1 gap-5 xl:grid-cols-[minmax(0,1fr)_340px]">
        <RevenueOccupancyChart trend={data.trend} today={data.today} showRevenue={canViewRevenue} />
        <RoomStatusCard roomStatus={data.roomStatus} onUpdate={() => navigate("/partner/room-board")} />
      </div>

      {!PARTNER_USE_MOCK && !insights && insightsLoading && <InsightsSkeleton />}
      {insightsState.failed && !insights && !insightsLoading && (
        <div role="alert" className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-red-100 bg-white px-5 py-4 text-sm text-slate-700">
          <span>Không tải được số liệu điều hành (hiệu suất, khách và đơn, chất lượng).</span>
          <button type="button" onClick={() => setReloadCount((count) => count + 1)} className="inline-flex items-center gap-1.5 rounded-xl bg-[#1677FF] px-3 py-1.5 text-xs font-semibold text-white">
            <RefreshOutlined sx={{ fontSize: 16 }} /> Thử lại
          </button>
        </div>
      )}
      <div className={`space-y-5 transition-opacity ${insightsLoading ? "opacity-60" : ""}`} aria-busy={insightsLoading}>
        {insights?.performance && <PerformanceSection period={state.period} performance={insights.performance} occupancyTargetPct={data.kpis.occupancyTargetPct} />}
        {insights?.demand && <DemandSection demand={insights.demand} />}
        {insights?.quality && <QualitySection quality={insights.quality} />}
      </div>

      <RecentBookingsTable bookings={data.recentBookings} totalBookings={data.totalBookings} />
    </div>
  );
};

export const PartnerHome = () => (
  <HotelRequired>{(hotel) => <PartnerDashboard key={hotel.id} hotel={hotel} />}</HotelRequired>
);

export default PartnerHome;
