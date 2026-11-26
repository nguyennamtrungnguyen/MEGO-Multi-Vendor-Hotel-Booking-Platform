import type { ForecastPoint } from "../../types/partner.types";
import { formatDate, formatDayMonth, formatWeekday, isWeekend } from "../../utils/formatters";
import { Card } from "./dashboardParts";

const WIDTH = 680;
const HEIGHT = 200;
const PAD = { top: 12, right: 12, bottom: 28, left: 34 };
const PLOT_W = WIDTH - PAD.left - PAD.right;
const PLOT_H = HEIGHT - PAD.top - PAD.bottom;

/** Công suất dự kiến các ngày tới theo đơn đã xác nhận (chưa tính khách đặt thêm). */
export const OccupancyForecastChart = ({ forecast, targetPct }: { forecast: ForecastPoint[]; targetPct: number }) => {
  if (forecast.length === 0) return null;
  const slot = PLOT_W / forecast.length;
  const barWidth = Math.min(28, slot * 0.62);
  const y = (pct: number) => PAD.top + PLOT_H - (Math.min(100, pct) / 100) * PLOT_H;
  const peak = forecast.reduce((best, point) => (point.occupancyPct > best.occupancyPct ? point : best), forecast[0]);
  const totalRooms = forecast[0].totalRooms;

  return (
    <Card
      title={`Công suất dự kiến ${forecast.length} ngày tới`}
      hint={totalRooms > 0 ? `Theo đơn đã xác nhận, trên ${totalRooms} phòng đang mở bán. Cao nhất: ${peak.occupancyPct}% (${formatDayMonth(peak.date)}).` : "Chưa có hạng phòng nào đang mở bán."}
    >
      <svg viewBox={`0 0 ${WIDTH} ${HEIGHT}`} className="h-auto w-full" role="img" aria-label="Biểu đồ công suất dự kiến các ngày tới">
        {[0, 50, 100].map((tick) => (
          <g key={tick}>
            <line x1={PAD.left} x2={WIDTH - PAD.right} y1={y(tick)} y2={y(tick)} stroke="#E2E8F0" strokeDasharray={tick === 0 ? undefined : "4 4"} />
            <text x={PAD.left - 6} y={y(tick) + 4} textAnchor="end" className="fill-slate-400 text-[11px]">{tick}%</text>
          </g>
        ))}
        <line x1={PAD.left} x2={WIDTH - PAD.right} y1={y(targetPct)} y2={y(targetPct)} stroke="#0D9488" strokeDasharray="2 4" />
        {forecast.map((point, index) => {
          const x = PAD.left + slot * index + slot / 2;
          const reached = point.occupancyPct >= targetPct;
          const height = Math.max(0, PAD.top + PLOT_H - y(point.occupancyPct));
          return (
            <g key={point.date}>
              <title>{`${formatWeekday(point.date)}, ${formatDate(point.date)}: ${point.roomsBooked}/${point.totalRooms} phòng (${point.occupancyPct}%)`}</title>
              <rect x={x - barWidth / 2} y={y(point.occupancyPct)} width={barWidth} height={height} rx={5} fill={reached ? "#0D9488" : isWeekend(point.date) ? "#1677FF" : "#BFD4FF"} />
              {index % 2 === 0 && (
                <text x={x} y={HEIGHT - 8} textAnchor="middle" className={`text-[11px] ${isWeekend(point.date) ? "fill-[#1677FF] font-semibold" : "fill-slate-500"}`}>
                  {formatDayMonth(point.date)}
                </text>
              )}
            </g>
          );
        })}
      </svg>
      <p className="mt-1 flex flex-wrap gap-x-4 gap-y-1 text-[11px] text-slate-500">
        <span className="inline-flex items-center gap-1.5"><span className="h-2.5 w-2.5 rounded-sm bg-[#0D9488]" /> Đạt mục tiêu {targetPct}%</span>
        <span className="inline-flex items-center gap-1.5"><span className="h-2.5 w-2.5 rounded-sm bg-[#1677FF]" /> Cuối tuần</span>
        <span className="inline-flex items-center gap-1.5"><span className="h-2.5 w-2.5 rounded-sm bg-[#BFD4FF]" /> Ngày thường</span>
      </p>
    </Card>
  );
};

export default OccupancyForecastChart;
