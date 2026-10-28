import { useState } from "react";
import type { RevenueSeriesPoint } from "../../types/backend.types";
import { formatCompactVnd, formatVnd } from "../../utils/formatters";

/** Màu đã kiểm tra bằng validator dataviz (CVD ΔE ≥ 30, tương phản ≥ 3:1 cả sáng & tối) */
const NET_CLASS = "fill-[#1677FF] dark:fill-[#3B82F6]";
const COMMISSION_CLASS = "fill-[#D97706]";
const NET_SWATCH = "bg-[#1677FF] dark:bg-[#3B82F6]";
const COMMISSION_SWATCH = "bg-[#D97706]";

const WIDTH = 720;
const HEIGHT = 260;
const PAD = { top: 12, right: 12, bottom: 30, left: 56 };
const PLOT_W = WIDTH - PAD.left - PAD.right;
const PLOT_H = HEIGHT - PAD.top - PAD.bottom;
const GAP = 2;

const niceMax = (value: number) => {
  if (value <= 0) return 1_000_000;
  const magnitude = 10 ** Math.floor(Math.log10(value));
  const step = [1, 2, 2.5, 5, 10].map((factor) => factor * magnitude).find((candidate) => candidate * 4 >= value) ?? magnitude * 10;
  return step * 4;
};

const Legend = () => (
  <ul className="flex flex-wrap gap-4 text-xs font-semibold text-slate-600" aria-label="Chú giải">
    <li className="flex items-center gap-1.5"><span className={`h-2.5 w-2.5 rounded-sm ${NET_SWATCH}`} /> Đối tác thực nhận</li>
    <li className="flex items-center gap-1.5"><span className={`h-2.5 w-2.5 rounded-sm ${COMMISSION_SWATCH}`} /> Hoa hồng MeGo</li>
    <li className="text-slate-400">Cột = doanh thu gộp</li>
  </ul>
);

const Tooltip = ({ point }: { point: RevenueSeriesPoint }) => (
  <div className="pointer-events-none min-w-48 rounded-xl border border-slate-200 bg-white p-3 text-xs shadow-lg">
    <p className="mb-1 font-bold text-slate-900">{point.label}</p>
    <p className="flex justify-between gap-4 text-slate-600">Doanh thu gộp <span className="font-semibold text-slate-900">{formatVnd(point.grossAmount)}</span></p>
    <p className="flex justify-between gap-4 text-slate-600"><span className="flex items-center gap-1"><span className={`h-2 w-2 rounded-sm ${NET_SWATCH}`} />Thực nhận</span><span className="font-semibold text-slate-900">{formatVnd(point.netAmount)}</span></p>
    <p className="flex justify-between gap-4 text-slate-600"><span className="flex items-center gap-1"><span className={`h-2 w-2 rounded-sm ${COMMISSION_SWATCH}`} />Hoa hồng</span><span className="font-semibold text-slate-900">{formatVnd(point.commissionAmount)}</span></p>
    <p className="mt-1 text-slate-500">{point.bookings} giao dịch</p>
  </div>
);

/** Cột dọc theo thời gian (ngày / tuần). */
const TimeBars = ({ points }: { points: RevenueSeriesPoint[] }) => {
  const [hovered, setHovered] = useState<number | null>(null);
  const max = niceMax(Math.max(...points.map((point) => point.grossAmount)));
  const ticks = [0, 0.25, 0.5, 0.75, 1].map((ratio) => ratio * max);
  const slot = PLOT_W / Math.max(1, points.length);
  const barWidth = Math.max(4, Math.min(28, slot * 0.62));
  const y = (value: number) => PAD.top + PLOT_H - (value / max) * PLOT_H;
  const labelEvery = Math.ceil(points.length / 10);
  const active = hovered === null ? null : points[hovered];

  return (
    <div className="relative">
      <svg viewBox={`0 0 ${WIDTH} ${HEIGHT}`} className="h-auto w-full" role="img" aria-label="Biểu đồ doanh thu theo thời gian" onMouseLeave={() => setHovered(null)}>
        {ticks.map((tick) => (
          <g key={tick}>
            <line x1={PAD.left} x2={WIDTH - PAD.right} y1={y(tick)} y2={y(tick)} className="stroke-slate-200 dark:stroke-white/10" strokeWidth={1} />
            <text x={PAD.left - 8} y={y(tick) + 4} textAnchor="end" className="fill-slate-400 text-[11px]">{tick ? formatCompactVnd(tick).replace(" ₫", "") : "0"}</text>
          </g>
        ))}
        {points.map((point, index) => {
          const x = PAD.left + slot * index + (slot - barWidth) / 2;
          const netTop = y(point.netAmount);
          const commissionTop = y(point.grossAmount);
          const netHeight = Math.max(0, PAD.top + PLOT_H - netTop);
          const commissionHeight = Math.max(0, netTop - commissionTop - (point.commissionAmount ? GAP : 0));
          return (
            <g key={point.key} onMouseEnter={() => setHovered(index)}>
              <rect x={PAD.left + slot * index} y={PAD.top} width={slot} height={PLOT_H} fill="transparent" />
              {point.grossAmount > 0 && (
                <>
                  <rect x={x} y={netTop} width={barWidth} height={netHeight} rx={point.commissionAmount ? 0 : 4} className={`${NET_CLASS} ${hovered === index ? "opacity-100" : "opacity-90"}`} />
                  {commissionHeight > 0 && <rect x={x} y={commissionTop} width={barWidth} height={commissionHeight} rx={Math.min(4, commissionHeight / 2)} className={COMMISSION_CLASS} />}
                </>
              )}
              {index % labelEvery === 0 && (
                <text x={x + barWidth / 2} y={HEIGHT - 10} textAnchor="middle" className="fill-slate-400 text-[11px]">{point.label}</text>
              )}
            </g>
          );
        })}
      </svg>
      {active && hovered !== null && (
        // Cột nửa phải → neo tooltip theo mép phải để không tràn khỏi khung (nhất là trên mobile)
        <div
          className="absolute top-2 z-10"
          style={(() => {
            const pct = ((PAD.left + slot * (hovered + 0.5)) / WIDTH) * 100;
            return pct > 50 ? { right: `${100 - pct}%` } : { left: `${pct}%` };
          })()}
        >
          <Tooltip point={active} />
        </div>
      )}
    </div>
  );
};

/** Thanh ngang theo hạng phòng (tên dài nên không đặt dưới trục). */
const RoomTypeBars = ({ points }: { points: RevenueSeriesPoint[] }) => {
  const max = Math.max(1, ...points.map((point) => point.grossAmount));
  return (
    <ul className="space-y-3">
      {points.map((point) => (
        <li key={point.key} title={`${point.label}: thực nhận ${formatVnd(point.netAmount)}, hoa hồng ${formatVnd(point.commissionAmount)}`}>
          <div className="mb-1 flex items-baseline justify-between gap-3 text-sm">
            <span className="min-w-0 truncate font-semibold text-slate-800">{point.label}</span>
            <span className="whitespace-nowrap font-bold text-slate-900">{formatVnd(point.grossAmount)} <span className="text-xs font-normal text-slate-500">· {point.bookings} GD</span></span>
          </div>
          <div className="flex h-3 gap-0.5 overflow-hidden rounded bg-slate-100 dark:bg-white/5">
            <span className={`h-full ${NET_SWATCH}`} style={{ width: `${(point.netAmount / max) * 100}%` }} />
            {point.commissionAmount > 0 && <span className={`h-full rounded-r ${COMMISSION_SWATCH}`} style={{ width: `${(point.commissionAmount / max) * 100}%` }} />}
          </div>
        </li>
      ))}
    </ul>
  );
};

export type RevenueChartMode = "day" | "week" | "roomType";

const MODES: Array<{ value: RevenueChartMode; label: string }> = [
  { value: "day", label: "Theo ngày" },
  { value: "week", label: "Theo tuần" },
  { value: "roomType", label: "Theo hạng phòng" },
];

export const RevenueChart = ({ byDay, byWeek, byRoomType }: { byDay: RevenueSeriesPoint[]; byWeek: RevenueSeriesPoint[]; byRoomType: RevenueSeriesPoint[] }) => {
  const [mode, setMode] = useState<RevenueChartMode>("day");
  const [asTable, setAsTable] = useState(false);
  const points = mode === "day" ? byDay : mode === "week" ? byWeek : byRoomType;
  const empty = points.every((point) => point.grossAmount === 0);

  return (
    <section className="min-w-0 rounded-3xl border border-slate-200/80 bg-white p-5 sm:p-6">
      <div className="mb-4 flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
        <div>
          <h2 className="text-lg font-bold text-slate-900">Diễn biến doanh thu & hoa hồng</h2>
          <div className="mt-1"><Legend /></div>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <div role="tablist" aria-label="Cách nhóm dữ liệu" className="flex rounded-xl bg-slate-100 p-1 dark:bg-white/10">
            {MODES.map((item) => (
              <button key={item.value} type="button" role="tab" aria-selected={mode === item.value} onClick={() => setMode(item.value)} className={`whitespace-nowrap rounded-lg px-3 py-1.5 text-xs font-semibold ${mode === item.value ? "bg-white text-[#1677FF] shadow-sm" : "text-slate-600"}`}>
                {item.label}
              </button>
            ))}
          </div>
          <button type="button" aria-pressed={asTable} onClick={() => setAsTable((value) => !value)} className="rounded-lg px-2.5 py-1.5 text-xs font-semibold text-[#1677FF] hover:bg-blue-50 dark:hover:bg-blue-500/15">
            {asTable ? "Xem biểu đồ" : "Xem dạng bảng"}
          </button>
        </div>
      </div>

      {empty ? (
        <p className="rounded-2xl border border-dashed border-slate-300 px-6 py-12 text-center text-sm text-slate-500">Chưa có doanh thu ghi nhận trong khoảng này.</p>
      ) : asTable ? (
        <div className="max-h-80 overflow-auto">
          <table className="w-full text-sm">
            <thead className="sticky top-0 bg-slate-50 text-left text-[11px] font-bold uppercase text-slate-500 dark:bg-white/5">
              <tr><th className="px-3 py-2">Nhóm</th><th className="px-3 py-2 text-right">Doanh thu gộp</th><th className="px-3 py-2 text-right">Hoa hồng</th><th className="px-3 py-2 text-right">Thực nhận</th><th className="px-3 py-2 text-right">GD</th></tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {points.filter((point) => point.grossAmount > 0).map((point) => (
                <tr key={point.key}>
                  <td className="px-3 py-2 text-slate-800">{point.label}</td>
                  <td className="px-3 py-2 text-right font-semibold text-slate-900">{formatVnd(point.grossAmount)}</td>
                  <td className="px-3 py-2 text-right text-slate-700">{formatVnd(point.commissionAmount)}</td>
                  <td className="px-3 py-2 text-right text-slate-700">{formatVnd(point.netAmount)}</td>
                  <td className="px-3 py-2 text-right text-slate-500">{point.bookings}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : mode === "roomType" ? (
        <RoomTypeBars points={points} />
      ) : (
        <TimeBars key={mode} points={points} />
      )}
    </section>
  );
};

export default RevenueChart;
