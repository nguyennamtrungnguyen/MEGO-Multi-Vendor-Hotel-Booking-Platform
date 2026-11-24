import AccountBalanceWalletOutlined from "@mui/icons-material/AccountBalanceWalletOutlined";
import type { BookingDto } from "../../types/backend.types";
import { formatVnd } from "../../utils/formatters";

const cardClass = "rounded-3xl border border-slate-200/80 bg-white p-5";

/**
 * Dòng tiền qua MeGo: khách thanh toán vào tài khoản MeGo, khách sạn không phải xác nhận đã nhận tiền.
 * MeGo giữ tiền tới khi khách trả phòng rồi chuyển phần doanh thu (trừ hoa hồng) cho khách sạn.
 */
export const MeGoPaymentNote = ({ booking }: { booking: BookingDto }) => {
  const paid = ["PAID", "REFUNDING", "PARTIALLY_REFUNDED", "REFUNDED"].includes(booking.paymentStatus);
  if (!paid) return null;

  let tone = "bg-sky-50 text-sky-800";
  let title = "MeGo đang giữ tiền của đơn này";
  let text = `Khách đã thanh toán ${formatVnd(booking.paidAmount || booking.totalAmount)} qua MeGo. Bạn không cần xác nhận đã nhận tiền; MeGo sẽ chuyển phần doanh thu (đã trừ hoa hồng) cho khách sạn sau khi khách trả phòng.`;

  if (booking.status === "COMPLETED") {
    tone = "bg-emerald-50 text-emerald-800";
    title = "Khách đã trả phòng, MeGo chuyển tiền cho khách sạn";
    text = "Doanh thu đơn này (đã trừ hoa hồng) được MeGo tự động chuyển vào tài khoản ngân hàng của khách sạn. Xem chi tiết tại Doanh thu và Đối soát.";
  } else if (booking.status === "CANCELLED" || booking.paymentStatus === "PARTIALLY_REFUNDED" || booking.paymentStatus === "REFUNDED") {
    tone = "bg-slate-50 text-slate-700";
    title = booking.paymentStatus === "REFUNDING" ? "Đơn đã hủy, MeGo đang hoàn tiền cho khách" : "Đơn đã hủy, MeGo đã hoàn tiền cho khách";
    text = "MeGo hoàn số tiền do khách sạn quyết định từ khoản đang giữ. Phần khách sạn giữ lại (nếu có) được ghi vào doanh thu như phí hủy.";
  }

  return (
    <section className={cardClass}>
      <div className={`flex items-start gap-3 rounded-2xl px-4 py-3 text-sm ${tone}`}>
        <AccountBalanceWalletOutlined sx={{ fontSize: 22 }} />
        <div>
          <p className="font-bold">{title}</p>
          <p className="mt-0.5">{text}</p>
        </div>
      </div>
    </section>
  );
};
