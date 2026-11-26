import { Link } from "react-router-dom";
import type { TodayBoardData } from "../../types/partner.types";
import { Section } from "./dashboardParts";

interface Tile {
  key: string;
  label: string;
  value: number;
  hint?: string;
  to: string;
  tone?: "alert";
}

/** Việc hôm nay của lễ tân. Yêu cầu hủy, quá giờ nhận phòng và đánh giá quá hạn đã nằm ở thanh "Việc cần xử lý" phía trên. */
export const TodayBoard = ({ board }: { board: TodayBoardData }) => {
  const tiles: Tile[] = [
    { key: "arrivals", label: "Khách đến hôm nay", value: board.arrivalsToday, hint: board.arrivalsPending > 0 ? `${board.arrivalsPending} chưa nhận phòng` : "Đã nhận phòng hết", to: "/partner/bookings?quick=ARRIVING_TODAY" },
    { key: "departures", label: "Khách trả phòng hôm nay", value: board.departuresToday, hint: board.departuresPending > 0 ? `${board.departuresPending} tới hạn chưa trả` : "Không có khách quá hạn", to: "/partner/bookings" },
    { key: "inhouse", label: "Đang lưu trú", value: board.inHouse, hint: "khách đang ở trong khách sạn", to: "/partner/room-board" },
    { key: "tomorrow", label: "Khách đến ngày mai", value: board.arrivalsTomorrow, hint: "đơn đã xác nhận", to: "/partner/bookings" },
    { key: "sellable", label: "Phòng còn bán tối nay", value: board.sellableTonight, hint: "trừ phòng đã có đơn và phòng bảo trì", to: "/partner/inventory" },
    { key: "clean", label: "Phòng cần dọn", value: board.roomsToClean, hint: board.roomsInMaintenance > 0 ? `${board.roomsInMaintenance} phòng đang bảo trì` : undefined, to: "/partner/room-board" },
  ];
  if (board.paymentDisputes > 0) {
    tiles.push({ key: "disputes", label: "Đơn bị khiếu nại thanh toán", value: board.paymentDisputes, hint: "cần theo dõi với MeGo", to: "/partner/bookings", tone: "alert" });
  }

  return (
    <Section title="Hôm nay" subtitle="Những gì cần chuẩn bị và theo dõi trong ngày">
      <div className="grid grid-cols-2 gap-3 md:grid-cols-3 xl:grid-cols-6">
        {tiles.map((tile) => (
          <Link
            key={tile.key}
            to={tile.to}
            className={`min-w-0 rounded-2xl border bg-white p-4 transition hover:border-[#1677FF] hover:shadow-sm ${tile.tone === "alert" ? "border-amber-300 bg-amber-50/60" : "border-slate-200/80"}`}
          >
            <p className="text-xs font-medium text-slate-500">{tile.label}</p>
            <p className={`mt-1 text-2xl font-extrabold tracking-tight ${tile.tone === "alert" ? "text-amber-700" : "text-slate-900"}`}>{tile.value}</p>
            {tile.hint && <p className="mt-0.5 text-[11px] leading-snug text-slate-400">{tile.hint}</p>}
          </Link>
        ))}
      </div>
    </Section>
  );
};

export default TodayBoard;
