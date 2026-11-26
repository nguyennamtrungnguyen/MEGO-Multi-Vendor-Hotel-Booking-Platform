import { Link } from "react-router-dom";
import type { DemandInsights } from "../../types/partner.types";
import { formatCompactVnd } from "../../utils/formatters";
import { formatNumber } from "./dashboardLabels";
import { BarList, Card, Section, Stat } from "./dashboardParts";

export const DemandSection = ({ demand }: { demand: DemandInsights }) => {
  const subtitle = demand.widened ? "Tính trên 30 ngày gần nhất để đủ mẫu" : "Đơn thật: đã xác nhận, hoặc đã trả tiền rồi hủy. Giữ chỗ hết hạn không tính";
  if (demand.bookings === 0) {
    return (
      <Section title="Khách và đơn đặt" subtitle={subtitle}>
        <Card><p className="py-4 text-center text-sm text-slate-500">Chưa có đơn nào trong kỳ này để phân tích.</p></Card>
      </Section>
    );
  }
  const rateTone = (value: number | null, limit: number) => (value !== null && value >= limit ? "text-red-600" : "text-slate-900");

  return (
    <Section title="Khách và đơn đặt" subtitle={subtitle}>
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <Card title="Cơ cấu đơn trong kỳ" hint={`${demand.bookings} đơn`}>
          <BarList items={demand.statusMix.map((bucket) => ({ label: bucket.label, value: bucket.count }))} />
          <div className="mt-4 grid grid-cols-2 gap-4 border-t border-slate-100 pt-4">
            <Stat label="Tỷ lệ hủy" value={formatNumber(demand.cancellationRatePct, "%")} tone={rateTone(demand.cancellationRatePct, 15)} hint="đơn đã trả tiền rồi hủy" />
            <Stat label="Tỷ lệ không đến" value={formatNumber(demand.noShowRatePct, "%")} tone={rateTone(demand.noShowRatePct, 5)} hint="trên số khách đến hạn" />
          </div>
          {demand.cancelReasons.length > 0 && (
            <div className="mt-4 border-t border-slate-100 pt-3">
              <p className="mb-2 text-xs font-semibold text-slate-600">Lý do hủy hàng đầu</p>
              <BarList items={demand.cancelReasons.map((bucket) => ({ label: bucket.label, value: bucket.count }))} color="bg-red-400" />
            </div>
          )}
        </Card>

        <Card title="Khách đặt phòng thế nào" hint="Tính trên các đơn không hủy">
          <div className="grid grid-cols-2 gap-4 2xl:grid-cols-4">
            <Stat label="Ở trung bình" value={formatNumber(demand.avgNights, " đêm")} />
            <Stat label="Đặt trước" value={formatNumber(demand.avgLeadDays, " ngày")} />
            <Stat label="Khách / đơn" value={formatNumber(demand.avgGuests)} />
            <Stat label="Có trẻ em" value={formatNumber(demand.childrenSharePct, "%")} />
          </div>
          <div className="mt-4 grid grid-cols-1 gap-4 border-t border-slate-100 pt-4 sm:grid-cols-2">
            <div>
              <p className="mb-2 text-xs font-semibold text-slate-600">Đặt trước bao lâu</p>
              <BarList items={demand.leadTime.map((bucket) => ({ label: bucket.label, value: bucket.count }))} color="bg-indigo-500" />
            </div>
            <div>
              <p className="mb-2 text-xs font-semibold text-slate-600">Số đêm ở</p>
              <BarList items={demand.stayLength.map((bucket) => ({ label: bucket.label, value: bucket.count }))} color="bg-cyan-500" />
            </div>
          </div>
        </Card>

        <Card title="Hạng phòng bán chạy" hint="Xếp theo số đêm phòng đã đặt">
          <BarList
            color="bg-teal-600"
            items={demand.topRoomTypes.map((type) => ({
              label: type.name,
              value: type.roomNights,
              extra: `đêm · ${type.bookings} đơn${type.revenue !== null ? ` · ${formatCompactVnd(type.revenue)}` : ""}`,
            }))}
          />
        </Card>

        <Card title="Ưu đãi và khách thành viên">
          <div className="grid grid-cols-2 gap-4">
            <Stat label="Đơn dùng voucher" value={formatNumber(demand.voucherSharePct, "%")} />
            {demand.discountTotal !== null && <Stat label="Tổng giảm giá" value={formatCompactVnd(demand.discountTotal)} />}
          </div>
          {demand.memberMix.length > 0 && (
            <div className="mt-4 border-t border-slate-100 pt-3">
              <p className="mb-2 text-xs font-semibold text-slate-600">Khách theo hạng thành viên</p>
              <BarList items={demand.memberMix.map((bucket) => ({ label: bucket.label, value: bucket.count }))} color="bg-amber-500" />
            </div>
          )}
          <p className="mt-3 text-[11px] text-slate-400">
            Muốn kéo thêm khách? <Link to="/partner/promotions" className="font-semibold text-[#1677FF] hover:underline">Tạo khuyến mãi</Link>
          </p>
        </Card>
      </div>
    </Section>
  );
};

export default DemandSection;
