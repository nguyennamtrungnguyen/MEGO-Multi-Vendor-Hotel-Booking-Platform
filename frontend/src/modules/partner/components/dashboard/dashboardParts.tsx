import type { ReactNode } from "react";
import TrendingDownOutlined from "@mui/icons-material/TrendingDownOutlined";
import TrendingUpOutlined from "@mui/icons-material/TrendingUpOutlined";

const number = new Intl.NumberFormat("vi-VN", { maximumFractionDigits: 1 });

/** Mục có tiêu đề trên Tổng quan. */
export const Section = ({ title, subtitle, children }: { title: string; subtitle?: string; children: ReactNode }) => (
  <section className="space-y-3" aria-label={title}>
    <div>
      <h2 className="text-base font-bold text-slate-900">{title}</h2>
      {subtitle && <p className="text-xs text-slate-500">{subtitle}</p>}
    </div>
    {children}
  </section>
);

export const Card = ({ title, hint, children, className = "" }: { title?: string; hint?: string; children: ReactNode; className?: string }) => (
  <article className={`min-w-0 rounded-3xl border border-slate-200/80 bg-white p-5 ${className}`}>
    {title && <h3 className="text-sm font-semibold text-slate-600">{title}</h3>}
    {hint && <p className="mt-0.5 text-xs text-slate-400">{hint}</p>}
    <div className={title ? "mt-3" : ""}>{children}</div>
  </article>
);

/** % thay đổi so với kỳ trước; null khi chưa có kỳ trước để so sánh. */
export const DeltaBadge = ({ value, suffix = "" }: { value: number | null | undefined; suffix?: string }) => {
  if (value === null || value === undefined) return <span className="text-slate-400">Chưa có kỳ trước để so sánh</span>;
  const up = value >= 0;
  const Icon = up ? TrendingUpOutlined : TrendingDownOutlined;
  return (
    <span className="inline-flex flex-wrap items-center gap-1.5">
      <span className={`inline-flex items-center gap-0.5 rounded-full px-2 py-0.5 font-bold ${up ? "bg-emerald-50 text-emerald-700" : "bg-red-50 text-red-600"}`}>
        <Icon sx={{ fontSize: 14 }} /> {up ? "+" : ""}{number.format(value)}%
      </span>
      {suffix}
    </span>
  );
};

export const Stat = ({ label, value, hint, tone = "text-slate-900" }: { label: string; value: ReactNode; hint?: ReactNode; tone?: string }) => (
  <div className="min-w-0">
    <p className="text-xs font-medium text-slate-500">{label}</p>
    <p className={`mt-0.5 text-xl font-extrabold tracking-tight ${tone}`}>{value}</p>
    {hint && <p className="text-[11px] text-slate-400">{hint}</p>}
  </div>
);

export interface BarItem {
  label: string;
  value: number;
  extra?: string;
}

/** Danh sách thanh ngang; độ dài theo giá trị lớn nhất trong danh sách. */
export const BarList = ({ items, color = "bg-[#1677FF]", empty = "Chưa có dữ liệu" }: { items: BarItem[]; color?: string; empty?: string }) => {
  const max = Math.max(1, ...items.map((item) => item.value));
  if (items.length === 0 || items.every((item) => item.value === 0)) return <p className="py-3 text-xs text-slate-400">{empty}</p>;
  return (
    <ul className="space-y-2">
      {items.map((item) => (
        <li key={item.label}>
          <div className="flex items-baseline justify-between gap-2 text-xs">
            <span className="min-w-0 truncate font-medium text-slate-700" title={item.label}>{item.label}</span>
            <span className="shrink-0 font-semibold text-slate-900">
              {number.format(item.value)}{item.extra && <span className="ml-1.5 font-normal text-slate-400">{item.extra}</span>}
            </span>
          </div>
          <div className="mt-1 h-1.5 rounded-full bg-slate-100">
            <div className={`h-1.5 rounded-full ${color}`} style={{ width: `${(item.value / max) * 100}%` }} />
          </div>
        </li>
      ))}
    </ul>
  );
};

export const InsightsSkeleton = () => (
  <div className="animate-pulse space-y-5" aria-busy="true" aria-label="Đang tải số liệu điều hành">
    <div className="h-28 rounded-3xl bg-white" />
    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
      {Array.from({ length: 4 }, (_, index) => <div key={index} className="h-32 rounded-3xl bg-white" />)}
    </div>
    <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
      <div className="h-64 rounded-3xl bg-white" />
      <div className="h-64 rounded-3xl bg-white" />
    </div>
  </div>
);
