import StarRounded from "@mui/icons-material/StarRounded";
import { Link } from "react-router-dom";
import type { QualityInsights } from "../../types/partner.types";
import { formatNumber } from "./dashboardLabels";
import { BarList, Card, Section, Stat } from "./dashboardParts";

const CRITERIA: Array<{ key: keyof QualityInsights["summary"]["criteria"]; label: string }> = [
  { key: "cleanliness", label: "Sạch sẽ" },
  { key: "service", label: "Phục vụ" },
  { key: "amenities", label: "Tiện nghi" },
  { key: "location", label: "Vị trí" },
  { key: "value", label: "Đáng tiền" },
];

export const QualitySection = ({ quality }: { quality: QualityInsights }) => {
  const { summary } = quality;
  const overall = summary.hotelAvgRating ?? null;
  const delta = quality.previousAverage !== null && summary.count > 0 ? Math.round((summary.average - quality.previousAverage) * 10) / 10 : null;
  const repliedPct = summary.count > 0 ? Math.round((summary.replied * 100) / summary.count) : null;
  const subtitle = quality.widened ? "Tính trên 30 ngày gần nhất để đủ mẫu" : "Đánh giá khách để lại trong kỳ";

  return (
    <Section title="Chất lượng và danh tiếng" subtitle={subtitle}>
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
        <Card title="Điểm đánh giá">
          <div className="flex items-end gap-2">
            <p className="text-4xl font-extrabold tracking-tight text-slate-900">{overall !== null ? formatNumber(Number(overall)) : "—"}</p>
            <StarRounded className="mb-1 text-amber-400" />
            <p className="mb-1 text-xs text-slate-400">điểm chung · {summary.hotelReviewCount} đánh giá</p>
          </div>
          <div className="mt-4 grid grid-cols-2 gap-4 border-t border-slate-100 pt-4">
            <Stat label="Trong kỳ" value={summary.count > 0 ? formatNumber(summary.average) : "—"} hint={`${summary.count} đánh giá mới`} />
            <Stat
              label="So với kỳ trước"
              value={delta === null ? "—" : `${delta > 0 ? "+" : ""}${formatNumber(delta)}`}
              tone={delta === null ? "text-slate-900" : delta < 0 ? "text-red-600" : "text-emerald-600"}
              hint={quality.previousCount > 0 ? `${quality.previousCount} đánh giá kỳ trước` : "Chưa có kỳ trước"}
            />
          </div>
          <p className="mt-3 text-[11px] text-slate-400">
            Khách để lại đánh giá: {formatNumber(quality.reviewRatePct, "%")} số lượt trả phòng trong kỳ
          </p>
        </Card>

        <Card title="Điểm theo tiêu chí" hint="Thang 5 điểm">
          {summary.count === 0 ? (
            <p className="py-3 text-xs text-slate-400">Chưa có đánh giá trong kỳ.</p>
          ) : (
            <BarList color="bg-amber-400" items={CRITERIA.map((criterion) => ({ label: criterion.label, value: summary.criteria[criterion.key] }))} />
          )}
        </Card>

        <Card title="Phản hồi khách">
          <div className="grid grid-cols-2 gap-4">
            <Stat label="Đã trả lời" value={formatNumber(repliedPct, "%")} hint={`${summary.replied}/${summary.count} đánh giá`} />
            <Stat label="Thời gian trả lời" value={formatNumber(summary.avgResponseHours, " giờ")} hint="trung bình" />
          </div>
          {quality.negativeUnreplied > 0 ? (
            <Link to="/partner/reviews" className="mt-4 block rounded-2xl border border-red-200 bg-red-50 px-4 py-3 text-sm font-semibold text-red-700 hover:bg-red-100">
              {quality.negativeUnreplied} đánh giá dưới 3 sao chưa được trả lời. Trả lời ngay →
            </Link>
          ) : (
            <p className="mt-4 rounded-2xl bg-emerald-50 px-4 py-3 text-sm text-emerald-700">Không có đánh giá tiêu cực nào đang chờ trả lời.</p>
          )}
        </Card>
      </div>
    </Section>
  );
};

export default QualitySection;
