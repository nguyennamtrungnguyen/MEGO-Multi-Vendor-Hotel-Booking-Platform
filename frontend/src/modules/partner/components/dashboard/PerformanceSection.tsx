import type { DashboardPeriod, PerformanceInsights } from "../../types/partner.types";
import { formatCompactVnd, formatVnd } from "../../utils/formatters";
import { PERIOD_COPY } from "./dashboardLabels";
import { Card, DeltaBadge, Section } from "./dashboardParts";
import OccupancyForecastChart from "./OccupancyForecastChart";

interface PerformanceSectionProps {
  period: DashboardPeriod;
  performance: PerformanceInsights;
  occupancyTargetPct: number;
}

export const PerformanceSection = ({ period, performance, occupancyTargetPct }: PerformanceSectionProps) => {
  const comparison = PERIOD_COPY[period].comparison;
  return (
    <Section title="Hiệu suất kinh doanh" subtitle="Giá bán, hiệu quả khai thác phòng và đơn đã chốt cho thời gian tới">
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <Card title="Giá phòng bình quân (ADR)" hint="Doanh thu lưu trú trên mỗi đêm đã bán">
          <p className="whitespace-nowrap text-2xl font-extrabold tracking-tight text-slate-900" title={formatVnd(performance.adr)}>{formatCompactVnd(performance.adr)}</p>
          <p className="mt-2 text-xs text-slate-500"><DeltaBadge value={performance.adrChangePct} suffix={comparison} /></p>
        </Card>
        <Card title="Doanh thu mỗi phòng (RevPAR)" hint="Doanh thu lưu trú trên mỗi phòng đang mở bán">
          <p className="whitespace-nowrap text-2xl font-extrabold tracking-tight text-slate-900" title={formatVnd(performance.revpar)}>{formatCompactVnd(performance.revpar)}</p>
          <p className="mt-2 text-xs text-slate-500"><DeltaBadge value={performance.revparChangePct} suffix={comparison} /></p>
        </Card>
        <Card title="Doanh thu đã chốt cho thời gian tới" hint="Đơn đã xác nhận, khách chưa đến">
          <p className="whitespace-nowrap text-2xl font-extrabold tracking-tight text-slate-900" title={formatVnd(performance.onTheBooks)}>{formatCompactVnd(performance.onTheBooks)}</p>
          <p className="mt-2 text-xs text-slate-500">{performance.futureBookings} đơn sắp đến</p>
        </Card>
        <Card title="Đơn mới trong kỳ" hint="Đơn đã xác nhận được đặt trong kỳ">
          <p className="text-2xl font-extrabold tracking-tight text-slate-900">{performance.newBookings} <span className="text-base font-semibold text-slate-500">đơn</span></p>
          <p className="mt-2 text-xs text-slate-500"><DeltaBadge value={performance.newBookingsChangePct} suffix={comparison} /></p>
        </Card>
      </div>
      <OccupancyForecastChart forecast={performance.forecast} targetPct={occupancyTargetPct} />
    </Section>
  );
};

export default PerformanceSection;
