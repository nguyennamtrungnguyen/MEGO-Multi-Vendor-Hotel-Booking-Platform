import React, { useState, useEffect, useMemo } from "react";
import adminApi from "../services/adminApi";
import { toast } from "react-toastify";

export interface PartnerRevenueItem {
  id: string;
  code: string;
  name: string;
  hotelCode: string;
  location: string;
  orderCount: number;
  totalGmv: number;
  commissionRate: number;
  commissionAmount: number;
  netPayout: number;
  status: "paid" | "pending_w4" | "reconciling";
  statusLabel: string;
  bankInfo?: {
    bankName: string;
    accountNumber: string;
    accountHolder: string;
  };
}

export interface FinancialTransactionItem {
  id: string;
  txnCode: string;
  bookingCode: string;
  partnerName: string;
  type: "COMMISSION_IN" | "PAYOUT_OUT" | "REFUND_OUT" | "GATEWAY_FEE";
  typeLabel: string;
  amount: number;
  createdAt: string;
  status: "SUCCESS" | "PROCESSING" | "HOLD";
  statusLabel: string;
}

const DEFAULT_PARTNERS: PartnerRevenueItem[] = [
  {
    id: "p-01",
    code: "GS",
    name: "Grand Sunrise Boutique Hotel",
    hotelCode: "#HTL-8942",
    location: "Đà Nẵng",
    orderCount: 142,
    totalGmv: 128450000,
    commissionRate: 15.0,
    commissionAmount: 19267500,
    netPayout: 109182500,
    status: "paid",
    statusLabel: "Đã thanh toán đối tác",
    bankInfo: {
      bankName: "Vietcombank - CN Đà Nẵng",
      accountNumber: "0041000987654",
      accountHolder: "CONG TY TNHH SUNRISE DA NANG",
    },
  },
  {
    id: "p-02",
    code: "GO",
    name: "Grand Ocean Luxury Resort & Villas",
    hotelCode: "#HTL-0891",
    location: "Phú Quốc",
    orderCount: 348,
    totalGmv: 856300000,
    commissionRate: 15.9,
    commissionAmount: 136151700,
    netPayout: 720148300,
    status: "pending_w4",
    statusLabel: "Chờ thanh toán Payout",
    bankInfo: {
      bankName: "BIDV - CN Phú Quốc",
      accountNumber: "7601000123456",
      accountHolder: "CONG TY CP DAU TU GRAND OCEAN",
    },
  },
  {
    id: "p-03",
    code: "DG",
    name: "Danang Golden Bay Luxury Hotel",
    hotelCode: "#HTL-7721",
    location: "Đà Nẵng",
    orderCount: 216,
    totalGmv: 361200000,
    commissionRate: 14.0,
    commissionAmount: 50568000,
    netPayout: 310632000,
    status: "paid",
    statusLabel: "Đã thanh toán đối tác",
    bankInfo: {
      bankName: "Techcombank - CN Sông Hàn",
      accountNumber: "19034567890123",
      accountHolder: "HOA BINH GROUP CORP",
    },
  },
  {
    id: "p-04",
    code: "VP",
    name: "Vinpearl Resort & Spa Nha Trang Bay",
    hotelCode: "#HTL-5504",
    location: "Nha Trang",
    orderCount: 310,
    totalGmv: 589200000,
    commissionRate: 13.5,
    commissionAmount: 79542000,
    netPayout: 509658000,
    status: "paid",
    statusLabel: "Đã thanh toán đối tác",
    bankInfo: {
      bankName: "VietinBank - CN Khánh Hòa",
      accountNumber: "112000045678",
      accountHolder: "CTY CP VINPEARL NHA TRANG",
    },
  },
  {
    id: "p-05",
    code: "DE",
    name: "Dalat Edensee Lake Resort & Spa",
    hotelCode: "#HTL-1328",
    location: "Đà Lạt",
    orderCount: 76,
    totalGmv: 114000000,
    commissionRate: 12.0,
    commissionAmount: 13680000,
    netPayout: 100320000,
    status: "reconciling",
    statusLabel: "Chờ đối soát kế toán",
    bankInfo: {
      bankName: "Agribank - CN Lâm Đồng",
      accountNumber: "5400201098765",
      accountHolder: "CONG TY TNHH EDENSEE DALAT",
    },
  },
  {
    id: "p-06",
    code: "SM",
    name: "Sapa Misty Valley Ecoterm & Homestay",
    hotelCode: "#HTL-9912",
    location: "Sa Pa (Lào Cai)",
    orderCount: 52,
    totalGmv: 62400000,
    commissionRate: 10.0,
    commissionAmount: 6240000,
    netPayout: 56160000,
    status: "paid",
    statusLabel: "Đã thanh toán đối tác",
    bankInfo: {
      bankName: "MBBank - CN Lào Cai",
      accountNumber: "8888012345678",
      accountHolder: "HO KINH DOANH MISTY VALLEY SAPA",
    },
  },
  {
    id: "p-07",
    code: "LR",
    name: "Khu nghỉ dưỡng Lavender Đà Lạt",
    hotelCode: "#HTL-2026-SEED1",
    location: "Đà Lạt",
    orderCount: 88,
    totalGmv: 125000000,
    commissionRate: 12.0,
    commissionAmount: 15000000,
    netPayout: 110000000,
    status: "reconciling",
    statusLabel: "Chờ đối soát kế toán",
    bankInfo: {
      bankName: "Vietcombank - CN Lâm Đồng",
      accountNumber: "0011008765432",
      accountHolder: "PHAM QUOC BAO",
    },
  },
  {
    id: "p-08",
    code: "MB",
    name: "MeGo Boutique Hotel & Suites",
    hotelCode: "#HTL-2026-0887",
    location: "Đà Nẵng",
    orderCount: 94,
    totalGmv: 85000000,
    commissionRate: 14.0,
    commissionAmount: 11900000,
    netPayout: 73100000,
    status: "pending_w4",
    statusLabel: "Chờ thanh toán Payout",
    bankInfo: {
      bankName: "Techcombank - CN Đà Nẵng",
      accountNumber: "19020087654321",
      accountHolder: "CONG TY TNHH BOUTIQUE MEGO",
    },
  },
  {
    id: "p-09",
    code: "HB",
    name: "Homestay Biển Xanh Phú Quốc",
    hotelCode: "#HTL-2026-0892",
    location: "Phú Quốc",
    orderCount: 46,
    totalGmv: 42000000,
    commissionRate: 10.0,
    commissionAmount: 4200000,
    netPayout: 37800000,
    status: "paid",
    statusLabel: "Đã thanh toán đối tác",
    bankInfo: {
      bankName: "VPBank - CN Phú Quốc",
      accountNumber: "1234567890",
      accountHolder: "LE THANH HUNG",
    },
  },
];

const DEFAULT_TRANSACTIONS: FinancialTransactionItem[] = [
  {
    id: "txn-1",
    txnCode: "#TXN-2026-9812",
    bookingCode: "#BK-2026-8942",
    partnerName: "Grand Ocean Luxury Resort & Villas",
    type: "COMMISSION_IN",
    typeLabel: "Thu hoa hồng booking",
    amount: 1420000,
    createdAt: "17/11/2026 22:45:10",
    status: "SUCCESS",
    statusLabel: "Thành công",
  },
  {
    id: "txn-2",
    txnCode: "#TXN-2026-9811",
    bookingCode: "#BK-2026-8890",
    partnerName: "Grand Sunrise Boutique Hotel",
    type: "PAYOUT_OUT",
    typeLabel: "Chi trả Payout đối tác",
    amount: 109182500,
    createdAt: "17/11/2026 16:30:00",
    status: "SUCCESS",
    statusLabel: "Thành công",
  },
  {
    id: "txn-3",
    txnCode: "#TXN-2026-9810",
    bookingCode: "#BK-2026-8845",
    partnerName: "Vinpearl Resort & Spa Nha Trang",
    type: "COMMISSION_IN",
    typeLabel: "Thu hoa hồng booking",
    amount: 2850000,
    createdAt: "17/11/2026 14:12:05",
    status: "SUCCESS",
    statusLabel: "Thành công",
  },
  {
    id: "txn-4",
    txnCode: "#TXN-2026-9809",
    bookingCode: "#BK-2026-8799",
    partnerName: "Dalat Edensee Lake Resort",
    type: "PAYOUT_OUT",
    typeLabel: "Tạm giữ Payout chờ đối soát",
    amount: 100320000,
    createdAt: "17/11/2026 11:20:44",
    status: "PROCESSING",
    statusLabel: "Đang đối soát",
  },
  {
    id: "txn-5",
    txnCode: "#TXN-2026-9808",
    bookingCode: "#BK-2026-8740",
    partnerName: "Homestay Biển Xanh Phú Quốc",
    type: "PAYOUT_OUT",
    typeLabel: "Chi trả Payout đối tác",
    amount: 37800000,
    createdAt: "17/11/2026 09:15:30",
    status: "SUCCESS",
    statusLabel: "Thành công",
  },
];

export const AdminFinancePage: React.FC = () => {
  const [partners, setPartners] = useState<PartnerRevenueItem[]>(DEFAULT_PARTNERS);
  const [transactions] = useState<FinancialTransactionItem[]>(DEFAULT_TRANSACTIONS);
  const [periodTab, setPeriodTab] = useState<"today" | "7days" | "month" | "quarter">("month");
  const [search, setSearch] = useState("");
  const [locationFilter, setLocationFilter] = useState("all");
  const [statusFilter, setStatusFilter] = useState<"all" | "paid" | "pending_w4" | "reconciling">("all");

  // Drawer chi tiết đối soát đối tác
  const [selectedPartner, setSelectedPartner] = useState<PartnerRevenueItem | null>(null);

  // Tải dữ liệu từ backend
  useEffect(() => {
    adminApi.getSettlements(periodTab, locationFilter, search).then((res) => {
      if (res && res.length > 0) {
        setPartners(
          res.map((r: any) => ({
            id: String(r.id),
            code: r.code || "HTL",
            name: r.name,
            hotelCode: r.hotelCode || `#HTL-${r.id}`,
            location: r.region || "Đà Nẵng",
            orderCount: r.orderCount || 10,
            totalGmv: r.totalGmv || 50000000,
            commissionRate: r.takeRate || 15.0,
            commissionAmount: r.commission || 7500000,
            netPayout: r.netPayout || 42500000,
            status: (r.status === "paid" ? "paid" : r.status === "pending_w4" ? "pending_w4" : "reconciling") as any,
            statusLabel:
              r.status === "paid"
                ? "Đã thanh toán đối tác"
                : r.status === "pending_w4"
                ? "Chờ thanh toán Payout"
                : "Chờ đối soát kế toán",
            bankInfo: {
              bankName: "Vietcombank",
              accountNumber: "0011008765432",
              accountHolder: r.name ? r.name.toUpperCase() : "DOI TAC MEGO",
            },
          }))
        );
      }
    });
  }, [periodTab, locationFilter, search]);

  // Bộ lọc bảng đối soát
  const filteredPartners = useMemo(() => {
    return partners.filter((p) => {
      const matchSearch =
        search.trim() === "" ||
        p.name.toLowerCase().includes(search.toLowerCase()) ||
        p.hotelCode.toLowerCase().includes(search.toLowerCase()) ||
        p.location.toLowerCase().includes(search.toLowerCase());

      const matchLocation = locationFilter === "all" || p.location.includes(locationFilter);
      const matchStatus = statusFilter === "all" || p.status === statusFilter;

      return matchSearch && matchLocation && matchStatus;
    });
  }, [partners, search, locationFilter, statusFilter]);

  // Format tiền tệ VND
  const formatMoney = (val: number) => {
    return val.toLocaleString("vi-VN") + " ₫";
  };

  // Duyệt lệnh chi trả Payout
  const handleApprovePayout = async (partner: PartnerRevenueItem) => {
    try {
      await adminApi.approvePayout(partner.id, partner.netPayout);
      setPartners((prev) =>
        prev.map((item) =>
          item.id === partner.id
            ? { ...item, status: "paid", statusLabel: "Đã thanh toán đối tác" }
            : item
        )
      );
      if (selectedPartner?.id === partner.id) {
        setSelectedPartner({ ...partner, status: "paid", statusLabel: "Đã thanh toán đối tác" });
      }
      toast.success(`Đã ký duyệt chi trả Payout ${formatMoney(partner.netPayout)} cho "${partner.name}"!`);
    } catch {
      toast.error("Không thể xử lý lệnh Payout lúc này.");
    }
  };

  // Xuất báo cáo Excel / PDF
  const handleExportExcel = () => {
    toast.success("Đang tạo và tải xuống bảng đối soát tài chính MeGo (.xlsx)...");
  };

  const handleExportPdf = () => {
    toast.info("Đang tạo tệp Báo cáo thuế GTGT & Doanh thu hoa hồng MeGo (.pdf)...");
  };

  return (
    <div className="space-y-6 pb-12">
      {/* ── BREADCRUMB & HEADER ── */}
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4 pb-2 border-b border-slate-200/60">
        <div>
          <div className="text-[11px] font-semibold text-slate-400 mb-1 flex items-center gap-1.5">
            <span>Quản trị Hệ thống</span>
            <span>&gt;</span>
            <span>Tài chính &amp; Kế toán Sàn</span>
            <span>&gt;</span>
            <span className="text-slate-600 font-bold">Thống kê Doanh thu Hoa hồng &amp; Đối soát (P45)</span>
          </div>
          <div className="flex flex-wrap items-center gap-2.5">
            <h1 className="text-xl sm:text-2xl font-black text-slate-900 tracking-tight">
              Báo Cáo Doanh Thu Hoa Hồng &amp; Đối Soát Sàn
            </h1>
            <span className="text-xs font-bold px-2.5 py-0.5 rounded-full bg-emerald-50 text-emerald-700 border border-emerald-200">
              Finance &amp; Reconciliation Hub
            </span>
          </div>
          <p className="text-xs text-slate-500 mt-1 max-w-3xl">
            Quản trị dòng tiền GMV toàn hệ thống, doanh thu hoa hồng thực nhận của MeGo, chu kỳ đối soát và lịch giải ngân
            thanh toán Payout định kỳ cho các đối tác lưu trú.
          </p>
        </div>

        {/* Nút thao tác xuất báo cáo */}
        <div className="flex items-center gap-2.5 self-start lg:self-auto">
          <button
            type="button"
            onClick={handleExportExcel}
            className="px-3.5 py-2 bg-white border border-slate-200 hover:bg-slate-50 text-slate-700 text-xs font-bold rounded-xl shadow-2xs transition-all flex items-center gap-2"
          >
            <span>📥</span>
            <span>Xuất Excel (.xlsx)</span>
          </button>
          <button
            type="button"
            onClick={handleExportPdf}
            className="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold rounded-xl shadow-sm shadow-blue-500/20 transition-all flex items-center gap-2"
          >
            <span>📄</span>
            <span>Xuất Báo Cáo PDF / Thuế</span>
          </button>
        </div>
      </div>

      {/* ── KHU VỰC 1: BỘ CHỈ SỐ TÀI CHÍNH TỔNG QUAN (5 THẺ CHỈ SỐ CHUẨN ADMIN PORTAL) ── */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3.5">
        {/* Thẻ 1: GMV */}
        <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs transition-all hover:shadow-sm">
          <div className="flex items-center justify-between mb-2">
            <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">Tổng GMV đặt phòng</span>
            <span className="text-base">📦</span>
          </div>
          <div className="text-2xl font-black text-slate-900">48,65 Tỷ ₫</div>
          <div className="text-[11px] text-emerald-600 font-bold mt-1">↑ 18,8% so với kỳ trước</div>
        </div>

        {/* Thẻ 2: Doanh thu hoa hồng */}
        <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs transition-all hover:shadow-sm">
          <div className="flex items-center justify-between mb-2">
            <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">Doanh thu hoa hồng sàn</span>
            <span className="text-base">💰</span>
          </div>
          <div className="text-2xl font-black text-blue-600">6,08 Tỷ ₫</div>
          <div className="text-[11px] text-slate-400 mt-1">Tỷ lệ trung bình 12,5% (Take-rate)</div>
        </div>

        {/* Thẻ 3: Chờ đối soát */}
        <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs transition-all hover:shadow-sm">
          <div className="flex items-center justify-between mb-2">
            <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">Chờ đối soát kế toán</span>
            <span className="text-base">⏳</span>
          </div>
          <div className="text-2xl font-black text-amber-600">1,24 Tỷ ₫</div>
          <div className="text-[11px] text-slate-400 mt-1">86 giao dịch đang rà soát kỳ này</div>
        </div>

        {/* Thẻ 4: Chờ thanh toán */}
        <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs transition-all hover:shadow-sm">
          <div className="flex items-center justify-between mb-2">
            <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">Chờ thanh toán Payout</span>
            <span className="text-base">💳</span>
          </div>
          <div className="text-2xl font-black text-indigo-600">3,50 Tỷ ₫</div>
          <div className="text-[11px] text-slate-400 mt-1">Đang chờ lệnh giải ngân đối tác</div>
        </div>

        {/* Thẻ 5: Đã thanh toán */}
        <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs transition-all hover:shadow-sm">
          <div className="flex items-center justify-between mb-2">
            <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">Đã thanh toán đối tác</span>
            <span className="text-base">✅</span>
          </div>
          <div className="text-2xl font-black text-emerald-600">37,88 Tỷ ₫</div>
          <div className="text-[11px] text-slate-400 mt-1">Tổng tiền đã chuyển thành công</div>
        </div>
      </div>

      {/* ── BỘ LỌC KỲ XEM VÀ THỜI GIAN TINH GỌN ── */}
      <div className="bg-white p-3.5 rounded-2xl border border-slate-200/80 shadow-2xs flex flex-wrap items-center justify-between gap-3 text-xs">
        <div className="flex items-center gap-1.5">
          <span className="text-[11px] font-bold text-slate-500 uppercase mr-1">Kỳ Đối Soát:</span>
          {[
            { key: "today", label: "Hôm nay" },
            { key: "7days", label: "7 ngày qua" },
            { key: "month", label: "Tháng này (10/2026)" },
            { key: "quarter", label: "Quý 4/2026" },
          ].map((tab) => (
            <button
              key={tab.key}
              type="button"
              onClick={() => setPeriodTab(tab.key as any)}
              className={`px-3 py-1.5 rounded-xl font-bold transition-all ${
                periodTab === tab.key
                  ? "bg-blue-600 text-white shadow-xs"
                  : "bg-slate-50 hover:bg-slate-100 text-slate-700 border border-slate-200"
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>

        <div className="text-[11px] text-slate-500 font-medium flex items-center gap-2">
          <span className="w-2 h-2 rounded-full bg-emerald-500"></span>
          <span>Chu kỳ thanh toán kế toán: <strong>Thứ 4 hàng tuần</strong></span>
          <span className="text-slate-300">|</span>
          <span>Đợt thanh toán tiếp theo: <strong>24/10/2026</strong></span>
        </div>
      </div>

      {/* ── HÀNG GIỮA: KHU VỰC 2 (BIỂU ĐỒ KẾT HỢP) + KHU VỰC 3 (DOANH THU THEO PHÂN KHÚC) ── */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* KHU VỰC 2: Biểu đồ phân tích tài chính kết hợp */}
        <div className="lg:col-span-8 bg-white p-5 rounded-2xl border border-slate-200/80 shadow-2xs flex flex-col justify-between">
          <div>
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 mb-4">
              <div>
                <h3 className="text-base font-black text-slate-900">
                  Tăng Trưởng Dòng Tiền &amp; Doanh Thu Đối Soát
                </h3>
                <p className="text-xs text-slate-400 mt-0.5">
                  So sánh tương quan giữa Tổng giá trị đặt phòng (GMV), Doanh thu hoa hồng và Tiền chuyển cho đối tác
                </p>
              </div>

              {/* Chú thích biểu đồ */}
              <div className="flex flex-wrap items-center gap-3 text-xs font-semibold">
                <span className="flex items-center gap-1.5">
                  <span className="w-3 h-3 rounded bg-blue-600"></span>
                  <span className="text-slate-700">GMV Đặt phòng</span>
                </span>
                <span className="flex items-center gap-1.5">
                  <span className="w-3 h-3 rounded bg-emerald-500"></span>
                  <span className="text-slate-700">Hoa hồng MeGo</span>
                </span>
                <span className="flex items-center gap-1.5">
                  <span className="w-3 h-3 rounded bg-indigo-500"></span>
                  <span className="text-slate-700">Đã trả đối tác</span>
                </span>
              </div>
            </div>

            {/* Các cột biểu đồ kết hợp */}
            <div className="grid grid-cols-4 gap-4 sm:gap-8 pt-8 pb-3 items-end h-60 border-b border-slate-100">
              {[
                { week: "Tuần 1", sub: "01 - 07/10", gmv: 11.45, comm: 1.45, payout: 8.85, growth: "+12.4%" },
                { week: "Tuần 2", sub: "08 - 14/10", gmv: 12.65, comm: 1.58, payout: 9.82, growth: "+14.8%" },
                {
                  week: "Tuần 3 [Đỉnh]",
                  sub: "15 - 21/10",
                  gmv: 14.15,
                  comm: 1.78,
                  payout: 11.05,
                  highlight: true,
                  growth: "+22.5%",
                },
                { week: "Tuần 4", sub: "22 - 31/10", gmv: 10.4, comm: 1.27, payout: 8.16, growth: "+10.2%" },
              ].map((col) => (
                <div key={col.week} className="flex flex-col items-center gap-2 h-full justify-end group relative">
                  {/* Tooltip khi hover */}
                  <div className="opacity-0 group-hover:opacity-100 transition-opacity absolute -top-10 bg-slate-900 text-white text-[10px] py-1 px-2.5 rounded-lg pointer-events-none whitespace-nowrap shadow-lg z-10 font-mono">
                    GMV: {col.gmv}T • HH: {col.comm}T • Pay: {col.payout}T
                  </div>

                  <div className="flex items-end gap-1.5 sm:gap-2 h-full">
                    {/* Cột GMV */}
                    <div
                      className={`w-4 sm:w-7 rounded-t-lg transition-all ${
                        col.highlight ? "bg-blue-600 ring-2 ring-blue-400/40" : "bg-blue-600/90"
                      }`}
                      style={{ height: `${(col.gmv / 16) * 100}%` }}
                      title={`GMV: ${col.gmv} Tỷ VND`}
                    ></div>
                    {/* Cột Hoa hồng */}
                    <div
                      className="w-4 sm:w-7 bg-emerald-500 rounded-t-lg transition-all"
                      style={{ height: `${(col.comm / 16) * 100 * 3.5}%` }}
                      title={`Hoa hồng: ${col.comm} Tỷ VND`}
                    ></div>
                    {/* Cột Payout */}
                    <div
                      className="w-4 sm:w-7 bg-indigo-500 rounded-t-lg transition-all"
                      style={{ height: `${(col.payout / 16) * 100}%` }}
                      title={`Payout: ${col.payout} Tỷ VND`}
                    ></div>
                  </div>

                  <div className="text-center w-full">
                    <div className={`text-xs font-bold ${col.highlight ? "text-blue-700" : "text-slate-800"}`}>
                      {col.week}
                    </div>
                    <div className="text-[10px] text-slate-400">{col.sub}</div>
                    <span className="text-[10px] font-bold text-emerald-600 block mt-0.5">{col.growth}</span>
                  </div>
                </div>
              ))}
            </div>
          </div>

          <div className="pt-3 text-[11px] text-slate-500 flex flex-wrap items-center justify-between gap-2">
            <span>
              ℹ️ Hoa hồng được ghi nhận tự động khi khách check-out thành công. Các đơn hủy hoàn tiền không phát sinh phí hoa hồng.
            </span>
            <span className="font-bold text-slate-900">Doanh thu TB: ~1,52 Tỷ Hoa hồng / Tuần</span>
          </div>
        </div>

        {/* KHU VỰC 3: Phân tích doanh thu theo 4 phân khúc */}
        <div className="lg:col-span-4 bg-white p-5 rounded-2xl border border-slate-200/80 shadow-2xs flex flex-col justify-between space-y-4">
          <div>
            <div className="flex items-center justify-between">
              <h3 className="text-base font-black text-slate-900">Doanh Thu Theo Phân Khúc</h3>
              <span className="text-xs font-bold text-slate-400">4 nhóm cơ sở</span>
            </div>
            <p className="text-xs text-slate-400 mt-0.5">Tỷ trọng GMV và đóng góp hoa hồng thực tế</p>
          </div>

          <div className="space-y-3 text-xs">
            {/* Phân khúc 1: Resort & Khách sạn 5 sao */}
            <div className="p-3 rounded-xl bg-slate-50 border border-slate-100 space-y-1.5">
              <div className="flex items-center justify-between font-bold text-slate-800">
                <span className="flex items-center gap-1.5">
                  <span className="w-2.5 h-2.5 rounded-full bg-blue-600"></span>
                  Resort &amp; Khách sạn 5 sao
                </span>
                <span className="text-blue-700 font-black">52,6%</span>
              </div>
              <div className="flex items-baseline justify-between text-xs">
                <span className="font-extrabold text-slate-900">GMV: 25,60 Tỷ ₫</span>
                <span className="text-blue-600 font-bold">HH: 3,20 Tỷ ₫</span>
              </div>
              <div className="w-full bg-slate-200 h-1.5 rounded-full overflow-hidden">
                <div className="bg-blue-600 h-full rounded-full" style={{ width: "52.6%" }}></div>
              </div>
            </div>

            {/* Phân khúc 2: Khách sạn 3-4 sao */}
            <div className="p-3 rounded-xl bg-slate-50 border border-slate-100 space-y-1.5">
              <div className="flex items-center justify-between font-bold text-slate-800">
                <span className="flex items-center gap-1.5">
                  <span className="w-2.5 h-2.5 rounded-full bg-emerald-500"></span>
                  Khách sạn 3 – 4 sao
                </span>
                <span className="text-emerald-600 font-black">30,4%</span>
              </div>
              <div className="flex items-baseline justify-between text-xs">
                <span className="font-extrabold text-slate-900">GMV: 14,80 Tỷ ₫</span>
                <span className="text-emerald-600 font-bold">HH: 2,15 Tỷ ₫</span>
              </div>
              <div className="w-full bg-slate-200 h-1.5 rounded-full overflow-hidden">
                <div className="bg-emerald-500 h-full rounded-full" style={{ width: "30.4%" }}></div>
              </div>
            </div>

            {/* Phân khúc 3: Boutique Hotel */}
            <div className="p-3 rounded-xl bg-slate-50 border border-slate-100 space-y-1.5">
              <div className="flex items-center justify-between font-bold text-slate-800">
                <span className="flex items-center gap-1.5">
                  <span className="w-2.5 h-2.5 rounded-full bg-amber-500"></span>
                  Boutique Hotel
                </span>
                <span className="text-amber-600 font-black">11,1%</span>
              </div>
              <div className="flex items-baseline justify-between text-xs">
                <span className="font-extrabold text-slate-900">GMV: 5,40 Tỷ ₫</span>
                <span className="text-amber-600 font-bold">HH: 0,48 Tỷ ₫</span>
              </div>
              <div className="w-full bg-slate-200 h-1.5 rounded-full overflow-hidden">
                <div className="bg-amber-500 h-full rounded-full" style={{ width: "11.1%" }}></div>
              </div>
            </div>

            {/* Phân khúc 4: Homestay & Villa */}
            <div className="p-3 rounded-xl bg-slate-50 border border-slate-100 space-y-1.5">
              <div className="flex items-center justify-between font-bold text-slate-800">
                <span className="flex items-center gap-1.5">
                  <span className="w-2.5 h-2.5 rounded-full bg-indigo-500"></span>
                  Homestay &amp; Villa
                </span>
                <span className="text-indigo-600 font-black">5,9%</span>
              </div>
              <div className="flex items-baseline justify-between text-xs">
                <span className="font-extrabold text-slate-900">GMV: 2,85 Tỷ ₫</span>
                <span className="text-indigo-600 font-bold">HH: 0,25 Tỷ ₫</span>
              </div>
              <div className="w-full bg-slate-200 h-1.5 rounded-full overflow-hidden">
                <div className="bg-indigo-500 h-full rounded-full" style={{ width: "5.9%" }}></div>
              </div>
            </div>
          </div>

          {/* Thuế GTGT & Phí cổng thanh toán */}
          <div className="p-3 rounded-xl bg-blue-50/70 border border-blue-200 text-xs flex items-center justify-between">
            <div>
              <span className="text-[10px] font-bold text-slate-500 uppercase block">Thuế GTGT &amp; Phí Cổng Payment</span>
              <span className="text-slate-600 text-[11px]">Đã khấu trừ tự động qua VNPay</span>
            </div>
            <strong className="text-rose-600 font-black">-486.500.000 ₫</strong>
          </div>
        </div>
      </div>

      {/* ── KHU VỰC 4: BẢNG TRUNG TÂM ĐỐI SOÁT & THANH TOÁN ĐỐI TÁC ── */}
      <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs overflow-hidden">
        {/* Header bảng & Bộ lọc nhanh */}
        <div className="p-4 border-b border-slate-100 flex flex-col md:flex-row md:items-center justify-between gap-3 text-xs">
          <div>
            <h3 className="text-base font-black text-slate-900">Bảng Đối Soát Doanh Thu &amp; Chi Trả Đối Tác</h3>
            <p className="text-xs text-slate-400 mt-0.5">
              Danh sách chi tiết từng cơ sở lưu trú, doanh thu phòng, hoa hồng sàn thu và số tiền thực trả (Net Payout)
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {/* Ô tìm kiếm */}
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Tìm khách sạn, mã đối tác..."
              className="px-3 py-1.5 bg-slate-50 border border-slate-200 rounded-xl text-xs w-56 focus:outline-none focus:bg-white"
            />

            {/* Lọc trạng thái đối soát */}
            <select
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value as any)}
              className="px-3 py-1.5 bg-slate-50 border border-slate-200 rounded-xl text-xs font-semibold text-slate-700"
            >
              <option value="all">Tất cả trạng thái ({partners.length})</option>
              <option value="pending_w4">Chờ thanh toán Payout</option>
              <option value="reconciling">Chờ đối soát kế toán</option>
              <option value="paid">Đã thanh toán đối tác</option>
            </select>

            {/* Lọc khu vực */}
            <select
              value={locationFilter}
              onChange={(e) => setLocationFilter(e.target.value)}
              className="px-3 py-1.5 bg-slate-50 border border-slate-200 rounded-xl text-xs font-semibold text-slate-700"
            >
              <option value="all">Tất cả khu vực</option>
              <option value="Đà Nẵng">Đà Nẵng</option>
              <option value="Phú Quốc">Phú Quốc</option>
              <option value="Nha Trang">Nha Trang</option>
              <option value="Đà Lạt">Đà Lạt</option>
              <option value="Lào Cai">Sa Pa (Lào Cai)</option>
            </select>

            {(search || locationFilter !== "all" || statusFilter !== "all") && (
              <button
                type="button"
                onClick={() => {
                  setSearch("");
                  setLocationFilter("all");
                  setStatusFilter("all");
                }}
                className="px-2.5 py-1 text-rose-600 hover:bg-rose-50 rounded-xl font-bold transition-colors"
              >
                Xóa lọc
              </button>
            )}
          </div>
        </div>

        {/* Table Content */}
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-50/80 border-b border-slate-200/70 text-[11px] font-bold text-slate-400 uppercase tracking-wider">
              <tr>
                <th className="py-3 px-4 font-semibold">Đối tác &amp; Cơ sở lưu trú</th>
                <th className="py-3 px-4 font-semibold">Số đơn</th>
                <th className="py-3 px-4 font-semibold">Tổng GMV phòng</th>
                <th className="py-3 px-4 font-semibold">Tỷ lệ HH</th>
                <th className="py-3 px-4 font-semibold">Hoa hồng sàn thu</th>
                <th className="py-3 px-4 font-semibold">Net Payout đối tác</th>
                <th className="py-3 px-4 text-center font-semibold">Trạng thái đối soát</th>
                <th className="py-3 px-4 text-center font-semibold">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {filteredPartners.length === 0 ? (
                <tr>
                  <td colSpan={8} className="py-12 text-center text-slate-400">
                    <div className="text-3xl mb-2">🏨</div>
                    <div className="font-bold text-slate-700">Không tìm thấy đối tác nào phù hợp</div>
                    <div className="text-xs text-slate-400 mt-1">Thử thay đổi bộ lọc tìm kiếm hoặc khu vực</div>
                  </td>
                </tr>
              ) : (
                filteredPartners.map((item) => (
                  <tr key={item.id} className="hover:bg-slate-50/70 transition-colors">
                    {/* Đối tác */}
                    <td className="py-3.5 px-4">
                      <div className="flex items-center gap-2.5">
                        <div className="w-8 h-8 rounded-xl bg-blue-50 border border-blue-200 font-bold text-blue-700 flex items-center justify-center shrink-0 text-xs">
                          {item.code}
                        </div>
                        <div>
                          <div className="font-bold text-slate-900">{item.name}</div>
                          <div className="text-[11px] text-slate-400 font-mono">
                            {item.hotelCode} • {item.location}
                          </div>
                        </div>
                      </div>
                    </td>

                    {/* Số đơn */}
                    <td className="py-3.5 px-4 font-bold text-slate-800">{item.orderCount} đơn</td>

                    {/* Tổng GMV */}
                    <td className="py-3.5 px-4 font-extrabold text-slate-900">{formatMoney(item.totalGmv)}</td>

                    {/* Tỷ lệ hoa hồng */}
                    <td className="py-3.5 px-4">
                      <span className="px-2 py-0.5 rounded-full text-[10px] font-bold bg-blue-50 text-blue-700 border border-blue-200">
                        {item.commissionRate}%
                      </span>
                    </td>

                    {/* Hoa hồng sàn */}
                    <td className="py-3.5 px-4 font-bold text-blue-700">{formatMoney(item.commissionAmount)}</td>

                    {/* Net Payout */}
                    <td className="py-3.5 px-4 font-black text-slate-900">{formatMoney(item.netPayout)}</td>

                    {/* Trạng thái */}
                    <td className="py-3.5 px-4 text-center">
                      {item.status === "paid" ? (
                        <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-[10px] font-bold text-emerald-700 bg-emerald-50 border border-emerald-200">
                          <span className="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
                          Đã thanh toán
                        </span>
                      ) : item.status === "pending_w4" ? (
                        <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-[10px] font-bold text-blue-700 bg-blue-50 border border-blue-200">
                          <span className="w-1.5 h-1.5 rounded-full bg-blue-500"></span>
                          Chờ thanh toán
                        </span>
                      ) : (
                        <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-[10px] font-bold text-amber-700 bg-amber-50 border border-amber-200">
                          <span className="w-1.5 h-1.5 rounded-full bg-amber-500"></span>
                          Chờ đối soát
                        </span>
                      )}
                    </td>

                    {/* Thao tác */}
                    <td className="py-3.5 px-4 text-center">
                      <div className="flex items-center justify-center gap-1.5">
                        {/* Nút Xem chi tiết */}
                        <button
                          type="button"
                          onClick={() => setSelectedPartner(item)}
                          className="px-2.5 py-1 rounded-xl bg-blue-50 hover:bg-blue-600 text-blue-700 hover:text-white border border-blue-200 text-xs font-bold transition-colors"
                        >
                          Xem chi tiết
                        </button>

                        {/* Nút Ký duyệt Payout nếu đang chờ */}
                        {item.status === "pending_w4" && (
                          <button
                            type="button"
                            onClick={() => handleApprovePayout(item)}
                            className="px-2.5 py-1 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-bold shadow-xs transition-colors"
                          >
                            Ký Payout
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {/* Footer phân trang */}
        <div className="p-4 border-t border-slate-100 flex flex-col sm:flex-row items-center justify-between gap-3 text-xs text-slate-500">
          <span>
            Hiển thị <strong>{filteredPartners.length}</strong> / <strong>{partners.length}</strong> đối tác khách sạn • Chu kỳ đối soát Q4/2026
          </span>
          <div className="flex items-center gap-1">
            <button className="px-2.5 py-1 rounded-lg border border-slate-200 bg-blue-600 text-white font-bold">1</button>
          </div>
        </div>
      </div>

      {/* ── KHU VỰC 5: LỊCH SỬ GIAO DỊCH TÀI CHÍNH (REAL-TIME TRANSACTION LOGS) ── */}
      <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs overflow-hidden">
        <div className="p-4 border-b border-slate-100 flex items-center justify-between">
          <div>
            <h3 className="text-base font-black text-slate-900 flex items-center gap-2">
              <span>📜</span>
              <span>Lịch Sử Giao Dịch Tài Chính &amp; Dòng Tiền Sàn</span>
            </h3>
            <p className="text-xs text-slate-400 mt-0.5">
              Ghi nhận biến động dòng tiền: thu phí hoa hồng, chi trả Payout đối tác, hoàn tiền khách hủy phòng
            </p>
          </div>
          <span className="text-[11px] font-bold text-slate-500">5 giao dịch gần nhất</span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-50 font-bold text-slate-500 uppercase text-[10px]">
              <tr>
                <th className="py-3 px-4">Mã Giao Dịch</th>
                <th className="py-3 px-4">Mã Booking</th>
                <th className="py-3 px-4">Đối Tác Thụ Hưởng</th>
                <th className="py-3 px-4">Loại Giao Dịch</th>
                <th className="py-3 px-4 text-right">Số Tiền (VND)</th>
                <th className="py-3 px-4">Thời Gian</th>
                <th className="py-3 px-4 text-center">Trạng Thái</th>
                <th className="py-3 px-4 text-center">Chứng Từ</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {transactions.map((tx) => (
                <tr key={tx.id} className="hover:bg-slate-50/70">
                  <td className="py-3 px-4 font-mono font-bold text-blue-700">{tx.txnCode}</td>
                  <td className="py-3 px-4 font-mono text-slate-700">{tx.bookingCode}</td>
                  <td className="py-3 px-4 font-bold text-slate-900">{tx.partnerName}</td>
                  <td className="py-3 px-4">
                    <span
                      className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${
                        tx.type === "COMMISSION_IN"
                          ? "bg-blue-50 text-blue-700 border border-blue-200"
                          : tx.type === "PAYOUT_OUT"
                          ? "bg-emerald-50 text-emerald-700 border border-emerald-200"
                          : "bg-slate-100 text-slate-700"
                      }`}
                    >
                      {tx.typeLabel}
                    </span>
                  </td>
                  <td className="py-3 px-4 text-right font-black">
                    <span className={tx.type === "COMMISSION_IN" ? "text-blue-700" : "text-slate-900"}>
                      {tx.type === "COMMISSION_IN" ? "+" : "-"}
                      {formatMoney(tx.amount)}
                    </span>
                  </td>
                  <td className="py-3 px-4 text-slate-500 font-mono text-[11px]">{tx.createdAt}</td>
                  <td className="py-3 px-4 text-center">
                    <span
                      className={`inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-bold ${
                        tx.status === "SUCCESS"
                          ? "bg-emerald-100 text-emerald-800"
                          : "bg-amber-100 text-amber-800"
                      }`}
                    >
                      <span
                        className={`w-1.5 h-1.5 rounded-full ${
                          tx.status === "SUCCESS" ? "bg-emerald-500" : "bg-amber-500"
                        }`}
                      ></span>
                      {tx.statusLabel}
                    </span>
                  </td>
                  <td className="py-3 px-4 text-center">
                    <button
                      type="button"
                      onClick={() => toast.info(`Xem chứng từ giao dịch ${tx.txnCode}`)}
                      className="px-2 py-1 text-blue-600 hover:bg-blue-50 rounded-lg font-bold text-[11px]"
                    >
                      Xem hóa đơn
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {/* ── DRAWER CHI TIẾT ĐỐI SOÁT & TÀI KHOẢN ĐỐI TÁC ── */}
      {selectedPartner && (
        <div className="fixed inset-0 z-50 flex items-center justify-end bg-slate-900/50 backdrop-blur-xs animate-in fade-in duration-150">
          <div className="bg-white w-full max-w-lg h-full shadow-2xl flex flex-col overflow-hidden animate-in slide-in-from-right duration-200">
            {/* Header Drawer */}
            <div className="p-5 border-b border-slate-100 flex items-center justify-between">
              <div>
                <span className="font-mono font-black text-xs text-blue-700 bg-blue-50 px-2.5 py-0.5 rounded-lg border border-blue-200">
                  {selectedPartner.hotelCode}
                </span>
                <h3 className="text-base font-black text-slate-900 mt-1">{selectedPartner.name}</h3>
                <span className="text-xs text-slate-400">{selectedPartner.location}</span>
              </div>
              <button
                type="button"
                onClick={() => setSelectedPartner(null)}
                className="p-1.5 text-slate-400 hover:text-slate-600 rounded-lg hover:bg-slate-100"
              >
                ✕
              </button>
            </div>

            {/* Nội dung chi tiết Drawer */}
            <div className="flex-1 overflow-y-auto p-5 space-y-5 text-xs">
              {/* Thẻ trạng thái Payout */}
              <div className="p-4 rounded-2xl bg-blue-50/70 border border-blue-200 space-y-2">
                <div className="flex items-center justify-between">
                  <span className="text-slate-600 font-medium">Trạng thái đối soát kỳ này:</span>
                  <span
                    className={`px-2.5 py-0.5 rounded-full font-bold text-[11px] ${
                      selectedPartner.status === "paid"
                        ? "bg-emerald-100 text-emerald-800"
                        : selectedPartner.status === "pending_w4"
                        ? "bg-blue-100 text-blue-800"
                        : "bg-amber-100 text-amber-800"
                    }`}
                  >
                    {selectedPartner.statusLabel}
                  </span>
                </div>
                <div className="flex items-center justify-between text-base font-black pt-1 border-t border-blue-200/60">
                  <span className="text-slate-700">Net Payout thực chuyển:</span>
                  <span className="text-slate-900">{formatMoney(selectedPartner.netPayout)}</span>
                </div>
              </div>

              {/* Thông tin tài khoản ngân hàng thụ hưởng */}
              <div className="p-4 rounded-2xl bg-slate-50 border border-slate-200 space-y-2">
                <div className="font-bold text-slate-900 text-xs flex items-center gap-1.5">
                  <span>🏦</span>
                  <span>Tài Khoản Ngân Hàng Nhận Payout</span>
                </div>
                <div className="space-y-1 text-slate-700">
                  <div className="flex justify-between">
                    <span className="text-slate-400">Ngân hàng:</span>
                    <strong className="text-slate-900">{selectedPartner.bankInfo?.bankName}</strong>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-slate-400">Số tài khoản:</span>
                    <strong className="font-mono text-blue-700">{selectedPartner.bankInfo?.accountNumber}</strong>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-slate-400">Chủ tài khoản:</span>
                    <strong className="text-slate-900">{selectedPartner.bankInfo?.accountHolder}</strong>
                  </div>
                </div>
              </div>

              {/* Chi tiết khấu trừ dòng tiền */}
              <div className="p-4 rounded-2xl bg-white border border-slate-200 space-y-2.5">
                <div className="font-bold text-slate-900 text-xs">Chi Tiết Tính Toán Dòng Tiền Kỳ Này</div>
                <div className="flex justify-between text-slate-600">
                  <span>Tổng GMV đặt phòng ({selectedPartner.orderCount} đơn hoàn tất):</span>
                  <strong className="text-slate-900">{formatMoney(selectedPartner.totalGmv)}</strong>
                </div>
                <div className="flex justify-between text-blue-700">
                  <span>Hoa hồng sàn MeGo thu ({selectedPartner.commissionRate}%):</span>
                  <strong>- {formatMoney(selectedPartner.commissionAmount)}</strong>
                </div>
                <div className="flex justify-between text-slate-500 text-[11px]">
                  <span>Thuế GTGT &amp; Phí chuyển khoản liên ngân hàng:</span>
                  <span>0 ₫ (MeGo miễn phí)</span>
                </div>
                <div className="pt-2 border-t border-slate-100 flex justify-between font-black text-sm">
                  <span>Số tiền thực chi trả (Net Payout):</span>
                  <span className="text-emerald-700">{formatMoney(selectedPartner.netPayout)}</span>
                </div>
              </div>

              {/* Danh sách mẫu đơn phòng kỳ đối soát */}
              <div className="space-y-2">
                <div className="font-bold text-slate-900 text-xs">Mẫu Đơn Đặt Phòng Cấu Thành Kỳ Này</div>
                <div className="border border-slate-200 rounded-xl overflow-hidden divide-y divide-slate-100 text-[11px]">
                  <div className="p-2.5 flex justify-between items-center bg-slate-50">
                    <div>
                      <span className="font-mono font-bold text-blue-700">#BK-2026-9042</span>
                      <div className="text-slate-500">Khách: Trần Hoàng Nam • 2 đêm</div>
                    </div>
                    <div className="text-right">
                      <div className="font-bold text-slate-900">4.500.000 ₫</div>
                      <div className="text-blue-600">HH: 675.000 ₫</div>
                    </div>
                  </div>

                  <div className="p-2.5 flex justify-between items-center bg-slate-50">
                    <div>
                      <span className="font-mono font-bold text-blue-700">#BK-2026-9038</span>
                      <div className="text-slate-500">Khách: Lê Phương Thảo • 3 đêm</div>
                    </div>
                    <div className="text-right">
                      <div className="font-bold text-slate-900">7.200.000 ₫</div>
                      <div className="text-blue-600">HH: 1.080.000 ₫</div>
                    </div>
                  </div>
                </div>
              </div>
            </div>

            {/* Footer Drawer */}
            <div className="p-4 border-t border-slate-100 flex items-center justify-between gap-2">
              <button
                type="button"
                onClick={() => toast.info(`Đang xuất bảng kê đối soát của ${selectedPartner.name}...`)}
                className="px-3 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold rounded-xl text-xs transition-colors"
              >
                Xuất Bảng Kê (.xlsx)
              </button>

              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => setSelectedPartner(null)}
                  className="px-3 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold rounded-xl text-xs"
                >
                  Đóng
                </button>
                {selectedPartner.status === "pending_w4" && (
                  <button
                    type="button"
                    onClick={() => handleApprovePayout(selectedPartner)}
                    className="px-4 py-2 bg-emerald-600 hover:bg-emerald-700 text-white font-bold rounded-xl text-xs shadow-xs transition-colors"
                  >
                    Ký Lệnh Payout
                  </button>
                )}
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default AdminFinancePage;
