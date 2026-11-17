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

const DEFAULT_PARTNERS_BASE: PartnerRevenueItem[] = [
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

// Cấu hình dữ liệu tài chính theo từng kỳ đối soát
const PERIOD_DATA = {
  today: {
    key: "today",
    label: "Hôm nay",
    rangeText: "18/11/2026 (00:00 - 23:59)",
    cycleInfo: "Chu kỳ đối soát: Theo ngày thời gian thực (Real-time Sync)",
    nextPayout: "Đợt kết chuyển kế tiếp: 24:00 đêm nay",
    multiplier: 0.033,
    gmvDisplay: "1,62 Tỷ ₫",
    gmvGrowth: "↑ 8,4% so với hôm qua",
    commDisplay: "202,5 Tr ₫",
    commTakeRate: "Tỷ lệ trung bình 12,5% (Take-rate)",
    reconcilingDisplay: "45,0 Tr ₫",
    reconcilingDesc: "3 giao dịch cần rà soát trong ngày",
    pendingPayoutDisplay: "120,0 Tr ₫",
    pendingPayoutDesc: "Lệnh giải ngân hỏa tốc trong ngày",
    paidDisplay: "1,25 Tỷ ₫",
    paidDesc: "Đã thanh toán chuyển khoản thành công",
    chartTitle: "Tăng Trưởng Dòng Tiền & Doanh Thu Trong Ngày (18/11/2026)",
    chartSub: "Theo dõi lượng đặt phòng, hoa hồng thu và giải ngân theo 4 khung giờ trong ngày",
    chartMax: 0.8,
    chartColumns: [
      { week: "00:00 - 06:00", sub: "Đêm & sáng sớm", gmv: 0.28, comm: 0.035, payout: 0.21, growth: "+5.1%" },
      { week: "06:00 - 12:00", sub: "Buổi sáng", gmv: 0.52, comm: 0.065, payout: 0.40, growth: "+11.2%" },
      { week: "12:00 - 18:00 [Đỉnh]", sub: "Buổi chiều", gmv: 0.58, comm: 0.073, payout: 0.45, highlight: true, growth: "+16.8%" },
      { week: "18:00 - 24:00", sub: "Buổi tối", gmv: 0.24, comm: 0.030, payout: 0.19, growth: "+4.5%" },
    ],
    avgText: "Doanh thu TB: ~202,5 Triệu Hoa hồng / Ngày",
    segments: [
      { name: "Resort & Khách sạn 5 sao", color: "bg-blue-600", textColor: "text-blue-700", pct: "52,6%", gmv: "852 Tr ₫", comm: "106,5 Tr ₫" },
      { name: "Khách sạn 3 – 4 sao", color: "bg-emerald-500", textColor: "text-emerald-600", pct: "30,4%", gmv: "492 Tr ₫", comm: "61,5 Tr ₫" },
      { name: "Boutique Hotel", color: "bg-amber-500", textColor: "text-amber-600", pct: "11,1%", gmv: "180 Tr ₫", comm: "22,5 Tr ₫" },
      { name: "Homestay & Villa", color: "bg-indigo-500", textColor: "text-indigo-600", pct: "5,9%", gmv: "96 Tr ₫", comm: "12,0 Tr ₫" },
    ],
    vatAndFee: "-16.200.000 ₫",
    transactions: [
      {
        id: "txn-t1",
        txnCode: "#TXN-2026-9812",
        bookingCode: "#BK-2026-8942",
        partnerName: "Grand Ocean Luxury Resort & Villas",
        type: "COMMISSION_IN" as const,
        typeLabel: "Thu hoa hồng booking",
        amount: 1420000,
        createdAt: "18/11/2026 14:45:10",
        status: "SUCCESS" as const,
        statusLabel: "Thành công",
      },
      {
        id: "txn-t2",
        txnCode: "#TXN-2026-9811",
        bookingCode: "#BK-2026-8890",
        partnerName: "Grand Sunrise Boutique Hotel",
        type: "PAYOUT_OUT" as const,
        typeLabel: "Chi trả Payout đối tác",
        amount: 3600000,
        createdAt: "18/11/2026 11:30:00",
        status: "SUCCESS" as const,
        statusLabel: "Thành công",
      },
      {
        id: "txn-t3",
        txnCode: "#TXN-2026-9810",
        bookingCode: "#BK-2026-8845",
        partnerName: "Vinpearl Resort & Spa Nha Trang",
        type: "COMMISSION_IN" as const,
        typeLabel: "Thu hoa hồng booking",
        amount: 2850000,
        createdAt: "18/11/2026 09:12:05",
        status: "SUCCESS" as const,
        statusLabel: "Thành công",
      },
    ],
  },
  "7days": {
    key: "7days",
    label: "7 ngày qua",
    rangeText: "12/11/2026 - 18/11/2026",
    cycleInfo: "Chu kỳ thanh toán kế toán: Thứ 4 hàng tuần",
    nextPayout: "Đợt thanh toán kế tiếp: Hôm nay (18/11/2026)",
    multiplier: 0.244,
    gmvDisplay: "11,85 Tỷ ₫",
    gmvGrowth: "↑ 14,2% so với 7 ngày trước",
    commDisplay: "1,48 Tỷ ₫",
    commTakeRate: "Tỷ lệ trung bình 12,5% (Take-rate)",
    reconcilingDisplay: "310,0 Tr ₫",
    reconcilingDesc: "21 giao dịch rà soát trong tuần",
    pendingPayoutDisplay: "850,0 Tr ₫",
    pendingPayoutDesc: "Lịch Payout Thứ 4 tuần này",
    paidDisplay: "9,21 Tỷ ₫",
    paidDesc: "Tổng Payout đã giải ngân tuần",
    chartTitle: "Tăng Trưởng Dòng Tiền & Doanh Thu 7 Ngày Qua",
    chartSub: "So sánh tương quan GMV, hoa hồng MeGo và chi trả đối tác từ Thứ 2 đến Chủ nhật",
    chartMax: 2.5,
    chartColumns: [
      { week: "Thứ 2", sub: "12/11", gmv: 1.42, comm: 0.18, payout: 1.10, growth: "+8.2%" },
      { week: "Thứ 3", sub: "13/11", gmv: 1.55, comm: 0.19, payout: 1.20, growth: "+9.5%" },
      { week: "Thứ 4", sub: "14/11", gmv: 1.68, comm: 0.21, payout: 1.31, growth: "+12.1%" },
      { week: "Thứ 5", sub: "15/11", gmv: 1.48, comm: 0.18, payout: 1.15, growth: "+7.8%" },
      { week: "Thứ 6 [Đỉnh]", sub: "16/11", gmv: 2.10, comm: 0.26, payout: 1.64, highlight: true, growth: "+21.4%" },
      { week: "Thứ 7", sub: "17/11", gmv: 1.95, comm: 0.24, payout: 1.52, growth: "+18.9%" },
      { week: "Chủ nhật", sub: "18/11", gmv: 1.67, comm: 0.21, payout: 1.30, growth: "+14.0%" },
    ],
    avgText: "Doanh thu TB: ~211,6 Triệu Hoa hồng / Ngày",
    segments: [
      { name: "Resort & Khách sạn 5 sao", color: "bg-blue-600", textColor: "text-blue-700", pct: "52,6%", gmv: "6,23 Tỷ ₫", comm: "779 Tr ₫" },
      { name: "Khách sạn 3 – 4 sao", color: "bg-emerald-500", textColor: "text-emerald-600", pct: "30,4%", gmv: "3,60 Tỷ ₫", comm: "450 Tr ₫" },
      { name: "Boutique Hotel", color: "bg-amber-500", textColor: "text-amber-600", pct: "11,1%", gmv: "1,32 Tỷ ₫", comm: "164 Tr ₫" },
      { name: "Homestay & Villa", color: "bg-indigo-500", textColor: "text-indigo-600", pct: "5,9%", gmv: "700 Tr ₫", comm: "88 Tr ₫" },
    ],
    vatAndFee: "-118.500.000 ₫",
    transactions: [
      {
        id: "txn-w1",
        txnCode: "#TXN-2026-9812",
        bookingCode: "#BK-2026-8942",
        partnerName: "Grand Ocean Luxury Resort & Villas",
        type: "COMMISSION_IN" as const,
        typeLabel: "Thu hoa hồng booking",
        amount: 1420000,
        createdAt: "18/11/2026 14:45:10",
        status: "SUCCESS" as const,
        statusLabel: "Thành công",
      },
      {
        id: "txn-w2",
        txnCode: "#TXN-2026-9811",
        bookingCode: "#BK-2026-8890",
        partnerName: "Grand Sunrise Boutique Hotel",
        type: "PAYOUT_OUT" as const,
        typeLabel: "Chi trả Payout đối tác",
        amount: 26640000,
        createdAt: "17/11/2026 16:30:00",
        status: "SUCCESS" as const,
        statusLabel: "Thành công",
      },
      {
        id: "txn-w3",
        txnCode: "#TXN-2026-9810",
        bookingCode: "#BK-2026-8845",
        partnerName: "Vinpearl Resort & Spa Nha Trang",
        type: "COMMISSION_IN" as const,
        typeLabel: "Thu hoa hồng booking",
        amount: 2850000,
        createdAt: "17/11/2026 14:12:05",
        status: "SUCCESS" as const,
        statusLabel: "Thành công",
      },
      {
        id: "txn-w4",
        txnCode: "#TXN-2026-9809",
        bookingCode: "#BK-2026-8799",
        partnerName: "Dalat Edensee Lake Resort",
        type: "PAYOUT_OUT" as const,
        typeLabel: "Tạm giữ Payout chờ đối soát",
        amount: 24478000,
        createdAt: "16/11/2026 11:20:44",
        status: "PROCESSING" as const,
        statusLabel: "Đang đối soát",
      },
      {
        id: "txn-w5",
        txnCode: "#TXN-2026-9808",
        bookingCode: "#BK-2026-8740",
        partnerName: "Homestay Biển Xanh Phú Quốc",
        type: "PAYOUT_OUT" as const,
        typeLabel: "Chi trả Payout đối tác",
        amount: 9223000,
        createdAt: "15/11/2026 09:15:30",
        status: "SUCCESS" as const,
        statusLabel: "Thành công",
      },
    ],
  },
  month: {
    key: "month",
    label: "Tháng này (11/2026)",
    rangeText: "01/11/2026 - 30/11/2026",
    cycleInfo: "Chu kỳ thanh toán kế toán: Thứ 4 hàng tuần",
    nextPayout: "Đợt thanh toán tiếp theo: 25/11/2026",
    multiplier: 1.0,
    gmvDisplay: "48,65 Tỷ ₫",
    gmvGrowth: "↑ 18,8% so với kỳ trước",
    commDisplay: "6,08 Tỷ ₫",
    commTakeRate: "Tỷ lệ trung bình 12,5% (Take-rate)",
    reconcilingDisplay: "1,24 Tỷ ₫",
    reconcilingDesc: "86 giao dịch đang rà soát kỳ này",
    pendingPayoutDisplay: "3,50 Tỷ ₫",
    pendingPayoutDesc: "Đang chờ lệnh giải ngân đối tác",
    paidDisplay: "37,88 Tỷ ₫",
    paidDesc: "Tổng tiền đã chuyển thành công",
    chartTitle: "Tăng Trưởng Dòng Tiền & Doanh Thu Đối Soát Tháng 11/2026",
    chartSub: "So sánh tương quan giữa Tổng giá trị đặt phòng (GMV), Doanh thu hoa hồng và Tiền chuyển cho đối tác",
    chartMax: 16.0,
    chartColumns: [
      { week: "Tuần 1", sub: "01 - 07/11", gmv: 11.45, comm: 1.45, payout: 8.85, growth: "+12.4%" },
      { week: "Tuần 2", sub: "08 - 14/11", gmv: 12.65, comm: 1.58, payout: 9.82, growth: "+14.8%" },
      { week: "Tuần 3 [Đỉnh]", sub: "15 - 21/11", gmv: 14.15, comm: 1.78, payout: 11.05, highlight: true, growth: "+22.5%" },
      { week: "Tuần 4", sub: "22 - 30/11", gmv: 10.4, comm: 1.27, payout: 8.16, growth: "+10.2%" },
    ],
    avgText: "Doanh thu TB: ~1,52 Tỷ Hoa hồng / Tuần",
    segments: [
      { name: "Resort & Khách sạn 5 sao", color: "bg-blue-600", textColor: "text-blue-700", pct: "52,6%", gmv: "25,60 Tỷ ₫", comm: "3,20 Tỷ ₫" },
      { name: "Khách sạn 3 – 4 sao", color: "bg-emerald-500", textColor: "text-emerald-600", pct: "30,4%", gmv: "14,80 Tỷ ₫", comm: "2,15 Tỷ ₫" },
      { name: "Boutique Hotel", color: "bg-amber-500", textColor: "text-amber-600", pct: "11,1%", gmv: "5,40 Tỷ ₫", comm: "0,48 Tỷ ₫" },
      { name: "Homestay & Villa", color: "bg-indigo-500", textColor: "text-indigo-600", pct: "5,9%", gmv: "2,85 Tỷ ₫", comm: "0,25 Tỷ ₫" },
    ],
    vatAndFee: "-486.500.000 ₫",
    transactions: [
      {
        id: "txn-1",
        txnCode: "#TXN-2026-9812",
        bookingCode: "#BK-2026-8942",
        partnerName: "Grand Ocean Luxury Resort & Villas",
        type: "COMMISSION_IN" as const,
        typeLabel: "Thu hoa hồng booking",
        amount: 1420000,
        createdAt: "17/11/2026 22:45:10",
        status: "SUCCESS" as const,
        statusLabel: "Thành công",
      },
      {
        id: "txn-2",
        txnCode: "#TXN-2026-9811",
        bookingCode: "#BK-2026-8890",
        partnerName: "Grand Sunrise Boutique Hotel",
        type: "PAYOUT_OUT" as const,
        typeLabel: "Chi trả Payout đối tác",
        amount: 109182500,
        createdAt: "17/11/2026 16:30:00",
        status: "SUCCESS" as const,
        statusLabel: "Thành công",
      },
      {
        id: "txn-3",
        txnCode: "#TXN-2026-9810",
        bookingCode: "#BK-2026-8845",
        partnerName: "Vinpearl Resort & Spa Nha Trang",
        type: "COMMISSION_IN" as const,
        typeLabel: "Thu hoa hồng booking",
        amount: 2850000,
        createdAt: "17/11/2026 14:12:05",
        status: "SUCCESS" as const,
        statusLabel: "Thành công",
      },
      {
        id: "txn-4",
        txnCode: "#TXN-2026-9809",
        bookingCode: "#BK-2026-8799",
        partnerName: "Dalat Edensee Lake Resort",
        type: "PAYOUT_OUT" as const,
        typeLabel: "Tạm giữ Payout chờ đối soát",
        amount: 100320000,
        createdAt: "17/11/2026 11:20:44",
        status: "PROCESSING" as const,
        statusLabel: "Đang đối soát",
      },
      {
        id: "txn-5",
        txnCode: "#TXN-2026-9808",
        bookingCode: "#BK-2026-8740",
        partnerName: "Homestay Biển Xanh Phú Quốc",
        type: "PAYOUT_OUT" as const,
        typeLabel: "Chi trả Payout đối tác",
        amount: 3780000,
        createdAt: "17/11/2026 09:15:30",
        status: "SUCCESS" as const,
        statusLabel: "Thành công",
      },
    ],
  },
  quarter: {
    key: "quarter",
    label: "Quý 4/2026",
    rangeText: "01/10/2026 - 31/12/2026",
    cycleInfo: "Chu kỳ quyết toán quý tài chính: Đợt Q4/2026",
    nextPayout: "Đợt tất toán quý: 31/12/2026",
    multiplier: 2.93,
    gmvDisplay: "142,50 Tỷ ₫",
    gmvGrowth: "↑ 24,5% so với Quý 3/2026",
    commDisplay: "17,81 Tỷ ₫",
    commTakeRate: "Tỷ lệ trung bình 12,5% (Take-rate)",
    reconcilingDisplay: "3,12 Tỷ ₫",
    reconcilingDesc: "215 giao dịch đang rà soát quý",
    pendingPayoutDisplay: "8,45 Tỷ ₫",
    pendingPayoutDesc: "Lệnh Payout quý & thưởng doanh số",
    paidDisplay: "113,12 Tỷ ₫",
    paidDesc: "Tổng Payout các chu kỳ trong quý",
    chartTitle: "Tăng Trưởng Dòng Tiền & Doanh Thu Quý 4/2026",
    chartSub: "Tổng kết GMV, hoa hồng MeGo và chi trả đối tác theo từng tháng trong Quý 4",
    chartMax: 60.0,
    chartColumns: [
      { week: "Tháng 10", sub: "01 - 31/10", gmv: 45.2, comm: 5.65, payout: 35.2, growth: "+14.2%" },
      { week: "Tháng 11 [Đỉnh]", sub: "01 - 30/11", gmv: 51.8, comm: 6.48, payout: 40.4, highlight: true, growth: "+26.8%" },
      { week: "Tháng 12 (Dự kiến)", sub: "01 - 31/12", gmv: 45.5, comm: 5.68, payout: 37.5, growth: "+18.5%" },
    ],
    avgText: "Doanh thu TB: ~5,93 Tỷ Hoa hồng / Tháng",
    segments: [
      { name: "Resort & Khách sạn 5 sao", color: "bg-blue-600", textColor: "text-blue-700", pct: "52,6%", gmv: "74,96 Tỷ ₫", comm: "9,37 Tỷ ₫" },
      { name: "Khách sạn 3 – 4 sao", color: "bg-emerald-500", textColor: "text-emerald-600", pct: "30,4%", gmv: "43,32 Tỷ ₫", comm: "5,42 Tỷ ₫" },
      { name: "Boutique Hotel", color: "bg-amber-500", textColor: "text-amber-600", pct: "11,1%", gmv: "15,82 Tỷ ₫", comm: "1,98 Tỷ ₫" },
      { name: "Homestay & Villa", color: "bg-indigo-500", textColor: "text-indigo-600", pct: "5,9%", gmv: "8,41 Tỷ ₫", comm: "1,05 Tỷ ₫" },
    ],
    vatAndFee: "-1.425.000.000 ₫",
    transactions: [
      {
        id: "txn-q1",
        txnCode: "#TXN-2026-9812",
        bookingCode: "#BK-2026-8942",
        partnerName: "Grand Ocean Luxury Resort & Villas",
        type: "COMMISSION_IN" as const,
        typeLabel: "Thu hoa hồng booking",
        amount: 1420000,
        createdAt: "17/11/2026 22:45:10",
        status: "SUCCESS" as const,
        statusLabel: "Thành công",
      },
      {
        id: "txn-q2",
        txnCode: "#TXN-2026-9750",
        bookingCode: "#BK-2026-8100",
        partnerName: "Vinpearl Resort & Spa Nha Trang",
        type: "PAYOUT_OUT" as const,
        typeLabel: "Chi trả Payout đối tác",
        amount: 320500000,
        createdAt: "31/10/2026 17:00:00",
        status: "SUCCESS" as const,
        statusLabel: "Thành công",
      },
      {
        id: "txn-q3",
        txnCode: "#TXN-2026-9640",
        bookingCode: "#BK-2026-7890",
        partnerName: "Danang Golden Bay Luxury Hotel",
        type: "PAYOUT_OUT" as const,
        typeLabel: "Chi trả Payout đối tác",
        amount: 185000000,
        createdAt: "24/10/2026 15:20:00",
        status: "SUCCESS" as const,
        statusLabel: "Thành công",
      },
    ],
  },
};

/**
 * Trợ giúp lưu tệp: Ưu tiên mở cửa sổ chọn thư mục lưu (Save File Picker) nếu trình duyệt hỗ trợ,
 * nếu không sẽ tự động tải thẳng vào thư mục Downloads của người dùng.
 */
async function saveOrDownloadFile(
  blob: Blob,
  filename: string,
  pickerOptions?: { description: string; accept: Record<string, string[]> }
) {
  if (typeof (window as any).showSaveFilePicker === "function") {
    try {
      const handle = await (window as any).showSaveFilePicker({
        suggestedName: filename,
        types: pickerOptions
          ? [
              {
                description: pickerOptions.description,
                accept: pickerOptions.accept,
              },
            ]
          : undefined,
      });
      const writable = await handle.createWritable();
      await writable.write(blob);
      await writable.close();
      toast.success(`Đã lưu tệp "${filename}" thành công!`);
      return;
    } catch (err: any) {
      if (err.name === "AbortError") {
        // Người dùng chủ động đóng hộp thoại lưu
        return;
      }
      console.warn("showSaveFilePicker bị từ chối, chuyển sang tải mặc định:", err);
    }
  }

  // Tải mặc định vào thư mục Downloads của trình duyệt
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  setTimeout(() => URL.revokeObjectURL(url), 1000);
  toast.success(`Đã tải xuống "${filename}" vào thư mục Downloads!`);
}

export const AdminFinancePage: React.FC = () => {
  const [periodTab, setPeriodTab] = useState<"today" | "7days" | "month" | "quarter">("month");
  const [search, setSearch] = useState("");
  const [locationFilter, setLocationFilter] = useState("all");
  const [statusFilter, setStatusFilter] = useState<"all" | "paid" | "pending_w4" | "reconciling">("all");

  // Dữ liệu đối tác theo kỳ đã chọn (tự động điều chỉnh theo hệ số thời gian)
  const [partners, setPartners] = useState<PartnerRevenueItem[]>(() => {
    return DEFAULT_PARTNERS_BASE.map((p) => ({ ...p }));
  });

  // Drawer chi tiết đối soát đối tác
  const [selectedPartner, setSelectedPartner] = useState<PartnerRevenueItem | null>(null);

  // Lấy cấu hình kỳ hiện tại
  const currentPeriod = PERIOD_DATA[periodTab];

  // Khi chuyển kỳ đối soát, tự động tái tính toán số liệu đối tác tương ứng
  useEffect(() => {
    const mult = currentPeriod.multiplier;
    const updated = DEFAULT_PARTNERS_BASE.map((p) => {
      const scaledOrders = Math.max(1, Math.round(p.orderCount * mult));
      const scaledGmv = Math.round(p.totalGmv * mult);
      const scaledComm = Math.round(scaledGmv * (p.commissionRate / 100));
      const scaledNet = scaledGmv - scaledComm;
      return {
        ...p,
        orderCount: scaledOrders,
        totalGmv: scaledGmv,
        commissionAmount: scaledComm,
        netPayout: scaledNet,
      };
    });
    setPartners(updated);
  }, [periodTab, currentPeriod.multiplier]);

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

  /**
   * XUẤT EXCEL (.xlsx / .csv với BOM UTF-8)
   * Xuất danh sách đối soát thực tế của kỳ đang chọn
   */
  const handleExportExcel = async () => {
    try {
      const nowStr = new Date().toISOString().slice(0, 10);
      const fileName = `Bao_Cao_Doi_Soat_Tai_Chinh_MeGo_${periodTab}_${nowStr}.csv`;

      // Tạo nội dung CSV chuẩn UTF-8 có BOM
      const BOM = "\uFEFF";
      const rows: string[][] = [
        ["CÔNG TY CỔ PHẦN DU LỊCH VÀ CÔNG NGHỆ MEGO - MEGO TRAVEL & HOSPITALITY"],
        ["BẢNG KÊ ĐỐI SOÁT DOANH THU HOA HỒNG & CHI TRẢ PAYOUT ĐỐI TÁC"],
        [`Kỳ đối soát: ${currentPeriod.label} (${currentPeriod.rangeText})`],
        [`Thời gian xuất: ${new Date().toLocaleString("vi-VN")}`],
        [`Người trích xuất: Vũ Hoàng Nam (Master Admin - Quản trị viên cấp cao)`],
        [`Tổng GMV kỳ này: ${currentPeriod.gmvDisplay}`, `Hoa hồng sàn MeGo: ${currentPeriod.commDisplay}`, `Đã thanh toán: ${currentPeriod.paidDisplay}`],
        [],
        [
          "STT",
          "Mã Khách Sạn",
          "Tên Cơ Sở Lưu Trú",
          "Khu Vực",
          "Số Đơn Hoàn Tất",
          "Tổng GMV Đặt Phòng (VND)",
          "Tỷ Lệ Hoa Hồng (%)",
          "Tiền Hoa Hồng MeGo Thu (VND)",
          "Số Tiền Thực Trả Net Payout (VND)",
          "Trạng Thái Đối Soát",
          "Ngân Hàng Thụ Hưởng",
          "Số Tài Khoản",
          "Tên Chủ Tài Khoản",
        ],
      ];

      filteredPartners.forEach((p, idx) => {
        rows.push([
          String(idx + 1),
          p.hotelCode,
          p.name,
          p.location,
          String(p.orderCount),
          String(p.totalGmv),
          `${p.commissionRate}%`,
          String(p.commissionAmount),
          String(p.netPayout),
          p.statusLabel,
          p.bankInfo?.bankName || "Vietcombank",
          p.bankInfo?.accountNumber || "",
          p.bankInfo?.accountHolder || "",
        ]);
      });

      // Tổng kết dòng cuối
      const totalOrders = filteredPartners.reduce((acc, curr) => acc + curr.orderCount, 0);
      const totalGmvVal = filteredPartners.reduce((acc, curr) => acc + curr.totalGmv, 0);
      const totalCommVal = filteredPartners.reduce((acc, curr) => acc + curr.commissionAmount, 0);
      const totalPayoutVal = filteredPartners.reduce((acc, curr) => acc + curr.netPayout, 0);

      rows.push([]);
      rows.push([
        "TỔNG CỘNG",
        "",
        "",
        "",
        String(totalOrders),
        String(totalGmvVal),
        "12.5%",
        String(totalCommVal),
        String(totalPayoutVal),
        "Hoàn tất tổng hợp",
        "",
        "",
        "",
      ]);

      const csvContent =
        BOM +
        rows
          .map((row) =>
            row
              .map((cell) => {
                const cellStr = cell === null || cell === undefined ? "" : String(cell);
                if (cellStr.includes(",") || cellStr.includes('"') || cellStr.includes("\n")) {
                  return `"${cellStr.replace(/"/g, '""')}"`;
                }
                return cellStr;
              })
              .join(",")
          )
          .join("\r\n");

      const blob = new Blob([csvContent], { type: "text/csv;charset=utf-8;" });

      await saveOrDownloadFile(blob, fileName, {
        description: "Bảng tính đối soát Excel (.csv)",
        accept: { "text/csv": [".csv"], "application/vnd.ms-excel": [".xls"] },
      });
    } catch (err) {
      console.error("Lỗi xuất Excel:", err);
      toast.error("Không thể xuất file Excel lúc này.");
    }
  };

  /**
   * XUẤT BÁO CÁO THUẾ GTGT & DOANH THU HOA HỒNG (PDF / PRINT)
   * Tạo văn bản báo cáo thuế chính thức, kích hoạt Print/Save-as-PDF và tải tệp bản sao về Downloads
   */
  const handleExportPdf = async () => {
    try {
      const nowStr = new Date().toISOString().slice(0, 10);
      const dateFormatted = new Date().toLocaleDateString("vi-VN");
      const fileName = `Bao_Cao_Thue_GTGT_Doanh_Thu_MeGo_${periodTab}_${nowStr}.html`;

      const totalOrders = filteredPartners.reduce((acc, curr) => acc + curr.orderCount, 0);
      const totalGmvVal = filteredPartners.reduce((acc, curr) => acc + curr.totalGmv, 0);
      const totalCommVal = filteredPartners.reduce((acc, curr) => acc + curr.commissionAmount, 0);
      const totalVat8 = Math.round(totalCommVal * 0.08);
      const gatewayFee = Math.round(totalGmvVal * 0.01);
      const totalPayoutVal = filteredPartners.reduce((acc, curr) => acc + curr.netPayout, 0);

      const htmlContent = `<!DOCTYPE html>
<html lang="vi">
<head>
  <meta charset="UTF-8" />
  <title>Báo Cáo Kê Khai Thuế GTGT & Doanh Thu Hoa Hồng - MeGo Platform</title>
  <style>
    @page { size: A4 portrait; margin: 15mm 15mm; }
    body { font-family: "Times New Roman", Times, serif; font-size: 13px; line-height: 1.5; color: #111; margin: 0; padding: 20px; background: #fff; }
    .header-table { width: 100%; border-collapse: collapse; margin-bottom: 20px; }
    .header-table td { vertical-align: top; }
    .title-box { text-align: center; margin: 25px 0; }
    .title-box h1 { font-size: 17px; font-weight: bold; margin: 0 0 5px 0; text-transform: uppercase; }
    .title-box p { font-style: italic; font-size: 12px; margin: 2px 0; color: #333; }
    .kpi-table, .data-table { width: 100%; border-collapse: collapse; margin-bottom: 20px; }
    .kpi-table th, .kpi-table td, .data-table th, .data-table td { border: 1px solid #444; padding: 6px 8px; text-align: left; }
    .kpi-table th, .data-table th { background-color: #f2f2f2; font-weight: bold; text-align: center; font-size: 11px; text-transform: uppercase; }
    .data-table td.num { text-align: right; }
    .data-table td.center { text-align: center; }
    .total-row { font-weight: bold; background-color: #fafafa; }
    .sign-table { width: 100%; margin-top: 35px; border-collapse: collapse; page-break-inside: avoid; }
    .sign-table td { width: 33.33%; text-align: center; vertical-align: top; }
    .sign-title { font-weight: bold; margin-bottom: 60px; }
    @media print {
      body { padding: 0; }
      .no-print { display: none !important; }
    }
  </style>
</head>
<body>
  <div class="no-print" style="background:#e0f2fe; border:1px solid #7dd3fc; padding:10px 16px; margin-bottom:20px; border-radius:8px; display:flex; justify-content:space-between; align-items:center;">
    <span style="font-family:Arial,sans-serif; font-size:13px; color:#0369a1; font-weight:bold;">
      🖨️ Hộp thoại in &amp; lưu PDF đang sẵn sàng. Chọn "Lưu dưới dạng PDF" (Save as PDF) để tải file PDF về máy.
    </span>
    <button onclick="window.print()" style="padding:6px 14px; background:#0284c7; color:#fff; border:none; border-radius:6px; cursor:pointer; font-weight:bold;">In / Lưu PDF</button>
  </div>

  <table class="header-table">
    <tr>
      <td style="width: 55%;">
        <strong>CÔNG TY CỔ PHẦN DU LỊCH &amp; CÔNG NGHỆ MEGO</strong><br />
        Mã số thuế (MST): <strong>0314892182</strong><br />
        Địa chỉ: Tầng 12, Tòa nhà MeGo Tower, 180 Nguyễn Thị Minh Khai, P. Võ Thị Sáu, Quận 3, TP.HCM<br />
        Hệ thống: Nền tảng Booking Khách sạn Trực tuyến MeGo Platform (mego.vn)
      </td>
      <td style="width: 45%; text-align: center;">
        <strong>CỘNG HÒA XÃ HỘI CHỦ NGHĨA VIỆT NAM</strong><br />
        <strong>Độc lập - Tự do - Hạnh phúc</strong><br />
        <span>-------------o0o-------------</span><br />
        <span style="font-style: italic; font-size: 11px;">TP. Hồ Chí Minh, ngày ${dateFormatted}</span>
      </td>
    </tr>
  </table>

  <div class="title-box">
    <h1>BÁO CÁO TỔNG HỢP DOANH THU HOA HỒNG SÀN &amp; KÊ KHAI NGHĨA VỤ THUẾ GTGT</h1>
    <p>Kỳ đối soát &amp; tính thuế: <strong>${currentPeriod.label}</strong> (Phạm vi: ${currentPeriod.rangeText})</p>
    <p>Căn cứ: Nghị định số 94/2023/NĐ-CP &amp; Hợp đồng dịch vụ kết nối đặt phòng trực tuyến đối tác lưu trú</p>
  </div>

  <h3 style="font-size: 12px; margin-bottom: 6px; text-transform: uppercase;">I. TỔNG HỢP NGHĨA VỤ THUẾ &amp; DÒNG TIỀN TRONG KỲ</h3>
  <table class="kpi-table">
    <tr>
      <th style="width: 5%;">STT</th>
      <th style="width: 55%;">Chỉ Tiêu Tài Chính &amp; Thuế</th>
      <th style="width: 25%;">Số Tiền (VND)</th>
      <th style="width: 15%;">Ghi Chú Nghiệp Vụ</th>
    </tr>
    <tr>
      <td style="text-align:center;">1</td>
      <td><strong>Tổng giá trị giao dịch đặt phòng hoàn tất (Gross GMV)</strong></td>
      <td style="text-align:right; font-weight:bold;">${formatMoney(totalGmvVal)}</td>
      <td>Tổng ${totalOrders} đơn phòng</td>
    </tr>
    <tr>
      <td style="text-align:center;">2</td>
      <td><strong>Doanh thu phí dịch vụ hoa hồng sàn MeGo thu (Take-rate TB 12,5%)</strong></td>
      <td style="text-align:right; font-weight:bold; color:#0284c7;">${formatMoney(totalCommVal)}</td>
      <td>Doanh thu tính thuế GTGT</td>
    </tr>
    <tr>
      <td style="text-align:center;">3</td>
      <td>Thuế Giá trị gia tăng (GTGT) đầu ra phát sinh (Tỷ lệ ưu đãi 8%)</td>
      <td style="text-align:right; font-weight:bold; color:#b91c1c;">${formatMoney(totalVat8)}</td>
      <td>Kê khai theo mẫu 01/GTGT</td>
    </tr>
    <tr>
      <td style="text-align:center;">4</td>
      <td>Chi phí dịch vụ cổng thanh toán điện tử &amp; liên ngân hàng (1% GMV)</td>
      <td style="text-align:right;">${formatMoney(gatewayFee)}</td>
      <td>Khấu trừ VNPay/MoMo/Visa</td>
    </tr>
    <tr>
      <td style="text-align:center;">5</td>
      <td><strong>Doanh thu thuần giữ lại sau thuế &amp; phí thanh toán</strong></td>
      <td style="text-align:right; font-weight:bold; color:#15803d;">${formatMoney(totalCommVal - totalVat8 - gatewayFee)}</td>
      <td>Lợi nhuận gộp dịch vụ MeGo</td>
    </tr>
    <tr>
      <td style="text-align:center;">6</td>
      <td><strong>Tổng số tiền đã và đang chi trả Net Payout cho các đối tác lưu trú</strong></td>
      <td style="text-align:right; font-weight:bold;">${formatMoney(totalPayoutVal)}</td>
      <td>9 cơ sở đối tác hợp lệ</td>
    </tr>
  </table>

  <h3 style="font-size: 12px; margin-bottom: 6px; text-transform: uppercase;">II. BẢNG KÊ CHI TIẾT TỪNG CƠ SỞ ĐỐI TÁC LƯU TRÚ</h3>
  <table class="data-table">
    <thead>
      <tr>
        <th style="width: 4%;">STT</th>
        <th style="width: 11%;">Mã Khách Sạn</th>
        <th style="width: 25%;">Tên Cơ Sở Lưu Trú</th>
        <th style="width: 12%;">Khu Vực</th>
        <th style="width: 8%;">Số Đơn</th>
        <th style="width: 14%;">Tổng GMV (VND)</th>
        <th style="width: 12%;">Hoa Hồng Sàn (VND)</th>
        <th style="width: 14%;">Net Payout (VND)</th>
      </tr>
    </thead>
    <tbody>
      ${filteredPartners
        .map(
          (p, i) => `
      <tr>
        <td class="center">${i + 1}</td>
        <td class="center"><strong>${p.hotelCode}</strong></td>
        <td>${p.name}</td>
        <td>${p.location}</td>
        <td class="center">${p.orderCount}</td>
        <td class="num">${formatMoney(p.totalGmv)}</td>
        <td class="num">${formatMoney(p.commissionAmount)}</td>
        <td class="num"><strong>${formatMoney(p.netPayout)}</strong></td>
      </tr>`
        )
        .join("")}
      <tr class="total-row">
        <td colspan="4" style="text-align:center;"><strong>TỔNG CỘNG KỲ ${currentPeriod.label.toUpperCase()}</strong></td>
        <td class="center"><strong>${totalOrders}</strong></td>
        <td class="num"><strong>${formatMoney(totalGmvVal)}</strong></td>
        <td class="num"><strong>${formatMoney(totalCommVal)}</strong></td>
        <td class="num"><strong>${formatMoney(totalPayoutVal)}</strong></td>
      </tr>
    </tbody>
  </table>

  <table class="sign-table">
    <tr>
      <td>
        <div class="sign-title">NGƯỜI LẬP BIỂU</div>
        <div style="font-weight:bold;">Vũ Hoàng Nam</div>
        <div style="font-size:11px; color:#555;">Master Admin - Quản trị Hệ thống</div>
      </td>
      <td>
        <div class="sign-title">KẾ TOÁN TRƯỞNG</div>
        <div style="font-weight:bold;">Lê Thị Diệu Anh</div>
        <div style="font-size:11px; color:#555;">Phòng Kế toán Tài chính MeGo</div>
      </td>
      <td>
        <div class="sign-title">TỔNG GIÁM ĐỐC ĐIỀU HÀNH</div>
        <div style="font-weight:bold;">(Ký, đóng dấu công ty)</div>
        <div style="font-size:11px; color:#555; margin-top:25px;">CÔNG TY CP DU LỊCH &amp; CÔNG NGHỆ MEGO</div>
      </td>
    </tr>
  </table>
</body>
</html>`;

      // 1. Mở cửa sổ in chuyên nghiệp để người dùng có thể "Save as PDF"
      const printWindow = window.open("", "_blank");
      if (printWindow) {
        printWindow.document.open();
        printWindow.document.write(htmlContent);
        printWindow.document.close();
        setTimeout(() => {
          printWindow.focus();
          printWindow.print();
        }, 350);
      }

      // 2. Đồng thời tải bản sao HTML / PDF về thư mục Downloads (hoặc mở Save Dialog)
      const blob = new Blob([htmlContent], { type: "text/html;charset=utf-8;" });
      await saveOrDownloadFile(blob, fileName, {
        description: "Báo cáo thuế & doanh thu MeGo (.html / .pdf)",
        accept: { "text/html": [".html"], "application/pdf": [".pdf"] },
      });
    } catch (err) {
      console.error("Lỗi xuất báo cáo thuế PDF:", err);
      toast.error("Không thể xuất báo cáo thuế lúc này.");
    }
  };

  /**
   * Xuất bảng kê đối soát riêng cho từng đối tác từ Drawer
   */
  const handleExportPartnerExcel = async (partner: PartnerRevenueItem) => {
    try {
      const nowStr = new Date().toISOString().slice(0, 10);
      const safeCode = partner.hotelCode.replace(/[^a-zA-Z0-9_-]/g, "");
      const fileName = `Bang_Ke_Doi_Soat_${safeCode}_${periodTab}_${nowStr}.csv`;

      const BOM = "\uFEFF";
      const rows = [
        ["CÔNG TY CỔ PHẦN DU LỊCH VÀ CÔNG NGHỆ MEGO"],
        [`BẢNG KÊ CHI TIẾT ĐỐI SOÁT ĐƠN PHÒNG & QUYẾT TOÁN PAYOUT`],
        [`Tên cơ sở lưu trú: ${partner.name}`, `Mã khách sạn: ${partner.hotelCode}`],
        [`Khu vực: ${partner.location}`, `Kỳ đối soát: ${currentPeriod.label}`],
        [`Tài khoản thụ hưởng: ${partner.bankInfo?.bankName} - STK: ${partner.bankInfo?.accountNumber} - Chủ TK: ${partner.bankInfo?.accountHolder}`],
        [],
        ["STT", "Mã Booking", "Khách Hàng", "Số Đêm", "Tổng Tiền Booking (VND)", "Tỷ Lệ Hoa Hồng (%)", "Hoa Hồng Sàn MeGo (VND)", "Thực Nhận Payout (VND)", "Trạng Thái"],
        ["1", "#BK-2026-9042", "Trần Hoàng Nam", "2", String(Math.round(partner.totalGmv * 0.4)), `${partner.commissionRate}%`, String(Math.round(partner.commissionAmount * 0.4)), String(Math.round(partner.netPayout * 0.4)), "Đã thanh toán"],
        ["2", "#BK-2026-9038", "Lê Phương Thảo", "3", String(Math.round(partner.totalGmv * 0.6)), `${partner.commissionRate}%`, String(Math.round(partner.commissionAmount * 0.6)), String(Math.round(partner.netPayout * 0.6)), partner.statusLabel],
        [],
        ["TỔNG CỘNG", "", "", String(partner.orderCount), String(partner.totalGmv), `${partner.commissionRate}%`, String(partner.commissionAmount), String(partner.netPayout), partner.statusLabel],
      ];

      const csvContent =
        BOM +
        rows
          .map((row) =>
            row
              .map((cell) => {
                const cellStr = cell === null || cell === undefined ? "" : String(cell);
                if (cellStr.includes(",") || cellStr.includes('"') || cellStr.includes("\n")) {
                  return `"${cellStr.replace(/"/g, '""')}"`;
                }
                return cellStr;
              })
              .join(",")
          )
          .join("\r\n");

      const blob = new Blob([csvContent], { type: "text/csv;charset=utf-8;" });
      await saveOrDownloadFile(blob, fileName, {
        description: "Bảng kê đối soát đối tác (.csv)",
        accept: { "text/csv": [".csv"], "application/vnd.ms-excel": [".xls"] },
      });
    } catch (err) {
      console.error("Lỗi xuất bảng kê đối tác:", err);
      toast.error("Không thể xuất bảng kê lúc này.");
    }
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
            className="px-3.5 py-2 bg-white border border-slate-200 hover:bg-slate-50 text-slate-700 text-xs font-bold rounded-xl shadow-2xs transition-all flex items-center gap-2 cursor-pointer active:scale-95"
            title="Xuất bảng đối soát doanh thu hoa hồng ra tệp Excel/CSV"
          >
            <span>📥</span>
            <span>Xuất Excel (.xlsx)</span>
          </button>
          <button
            type="button"
            onClick={handleExportPdf}
            className="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold rounded-xl shadow-sm shadow-blue-500/20 transition-all flex items-center gap-2 cursor-pointer active:scale-95"
            title="Xuất văn bản kê khai thuế GTGT và doanh thu hoa hồng sàn MeGo"
          >
            <span>📄</span>
            <span>Xuất Báo Cáo PDF / Thuế</span>
          </button>
        </div>
      </div>

      {/* ── BỘ LỌC KỲ XEM VÀ THỜI GIAN TINH GỌN (ĐẶT NGAY TRÊN KPI ĐỂ DỄ THEO DÕI) ── */}
      <div className="bg-white p-3.5 rounded-2xl border border-slate-200/80 shadow-2xs flex flex-wrap items-center justify-between gap-3 text-xs">
        <div className="flex items-center gap-1.5">
          <span className="text-[11px] font-bold text-slate-500 uppercase mr-1">Kỳ Đối Soát:</span>
          {[
            { key: "today", label: "Hôm nay" },
            { key: "7days", label: "7 ngày qua" },
            { key: "month", label: "Tháng này (11/2026)" },
            { key: "quarter", label: "Quý 4/2026" },
          ].map((tab) => (
            <button
              key={tab.key}
              type="button"
              onClick={() => setPeriodTab(tab.key as any)}
              className={`px-3 py-1.5 rounded-xl font-bold transition-all cursor-pointer ${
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
          <span>{currentPeriod.cycleInfo}</span>
          <span className="text-slate-300">|</span>
          <span><strong>{currentPeriod.nextPayout}</strong></span>
        </div>
      </div>

      {/* ── KHU VỰC 1: BỘ CHỈ SỐ TÀI CHÍNH TỔNG QUAN (5 THẺ CHỈ SỐ THAY ĐỔI ĐỘNG THEO KỲ) ── */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3.5">
        {/* Thẻ 1: GMV */}
        <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs transition-all hover:shadow-sm">
          <div className="flex items-center justify-between mb-2">
            <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">Tổng GMV đặt phòng</span>
            <span className="text-base">📦</span>
          </div>
          <div className="text-2xl font-black text-slate-900">{currentPeriod.gmvDisplay}</div>
          <div className="text-[11px] text-emerald-600 font-bold mt-1">{currentPeriod.gmvGrowth}</div>
        </div>

        {/* Thẻ 2: Doanh thu hoa hồng */}
        <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs transition-all hover:shadow-sm">
          <div className="flex items-center justify-between mb-2">
            <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">Doanh thu hoa hồng sàn</span>
            <span className="text-base">💰</span>
          </div>
          <div className="text-2xl font-black text-blue-600">{currentPeriod.commDisplay}</div>
          <div className="text-[11px] text-slate-400 mt-1">{currentPeriod.commTakeRate}</div>
        </div>

        {/* Thẻ 3: Chờ đối soát */}
        <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs transition-all hover:shadow-sm">
          <div className="flex items-center justify-between mb-2">
            <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">Chờ đối soát kế toán</span>
            <span className="text-base">⏳</span>
          </div>
          <div className="text-2xl font-black text-amber-600">{currentPeriod.reconcilingDisplay}</div>
          <div className="text-[11px] text-slate-400 mt-1">{currentPeriod.reconcilingDesc}</div>
        </div>

        {/* Thẻ 4: Chờ thanh toán */}
        <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs transition-all hover:shadow-sm">
          <div className="flex items-center justify-between mb-2">
            <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">Chờ thanh toán Payout</span>
            <span className="text-base">💳</span>
          </div>
          <div className="text-2xl font-black text-indigo-600">{currentPeriod.pendingPayoutDisplay}</div>
          <div className="text-[11px] text-slate-400 mt-1">{currentPeriod.pendingPayoutDesc}</div>
        </div>

        {/* Thẻ 5: Đã thanh toán */}
        <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs transition-all hover:shadow-sm">
          <div className="flex items-center justify-between mb-2">
            <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">Đã thanh toán đối tác</span>
            <span className="text-base">✅</span>
          </div>
          <div className="text-2xl font-black text-emerald-600">{currentPeriod.paidDisplay}</div>
          <div className="text-[11px] text-slate-400 mt-1">{currentPeriod.paidDesc}</div>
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
                  {currentPeriod.chartTitle}
                </h3>
                <p className="text-xs text-slate-400 mt-0.5">
                  {currentPeriod.chartSub}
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

            {/* Các cột biểu đồ kết hợp động */}
            <div
              className={`grid gap-3 sm:gap-6 pt-8 pb-3 items-end h-60 border-b border-slate-100`}
              style={{ gridTemplateColumns: `repeat(${currentPeriod.chartColumns.length}, minmax(0, 1fr))` }}
            >
              {currentPeriod.chartColumns.map((col: any) => (
                <div key={col.week} className="flex flex-col items-center gap-2 h-full justify-end group relative">
                  {/* Tooltip khi hover */}
                  <div className="opacity-0 group-hover:opacity-100 transition-opacity absolute -top-10 bg-slate-900 text-white text-[10px] py-1 px-2.5 rounded-lg pointer-events-none whitespace-nowrap shadow-lg z-10 font-mono">
                    GMV: {col.gmv}T • HH: {col.comm}T • Pay: {col.payout}T
                  </div>

                  <div className="flex items-end gap-1 sm:gap-2 h-full">
                    {/* Cột GMV */}
                    <div
                      className={`w-3 sm:w-6 rounded-t-lg transition-all ${
                        col.highlight ? "bg-blue-600 ring-2 ring-blue-400/40" : "bg-blue-600/90"
                      }`}
                      style={{ height: `${Math.min(100, Math.max(8, (col.gmv / currentPeriod.chartMax) * 100))}%` }}
                      title={`GMV: ${col.gmv} Tỷ VND`}
                    ></div>
                    {/* Cột Hoa hồng */}
                    <div
                      className="w-3 sm:w-6 bg-emerald-500 rounded-t-lg transition-all"
                      style={{ height: `${Math.min(100, Math.max(8, (col.comm / currentPeriod.chartMax) * 100 * 3.5))}%` }}
                      title={`Hoa hồng: ${col.comm} Tỷ VND`}
                    ></div>
                    {/* Cột Payout */}
                    <div
                      className="w-3 sm:w-6 bg-indigo-500 rounded-t-lg transition-all"
                      style={{ height: `${Math.min(100, Math.max(8, (col.payout / currentPeriod.chartMax) * 100))}%` }}
                      title={`Payout: ${col.payout} Tỷ VND`}
                    ></div>
                  </div>

                  <div className="text-center w-full">
                    <div className={`text-[11px] font-bold truncate ${col.highlight ? "text-blue-700" : "text-slate-800"}`}>
                      {col.week}
                    </div>
                    <div className="text-[10px] text-slate-400 truncate">{col.sub}</div>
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
            <span className="font-bold text-slate-900">{currentPeriod.avgText}</span>
          </div>
        </div>

        {/* KHU VỰC 3: Phân tích doanh thu theo 4 phân khúc */}
        <div className="lg:col-span-4 bg-white p-5 rounded-2xl border border-slate-200/80 shadow-2xs flex flex-col justify-between space-y-4">
          <div>
            <div className="flex items-center justify-between">
              <h3 className="text-base font-black text-slate-900">Doanh Thu Theo Phân Khúc</h3>
              <span className="text-xs font-bold text-slate-400">4 nhóm cơ sở</span>
            </div>
            <p className="text-xs text-slate-400 mt-0.5">Tỷ trọng GMV và đóng góp hoa hồng trong {currentPeriod.label}</p>
          </div>

          <div className="space-y-3 text-xs">
            {currentPeriod.segments.map((seg: any) => (
              <div key={seg.name} className="p-3 rounded-xl bg-slate-50 border border-slate-100 space-y-1.5">
                <div className="flex items-center justify-between font-bold text-slate-800">
                  <span className="flex items-center gap-1.5">
                    <span className={`w-2.5 h-2.5 rounded-full ${seg.color}`}></span>
                    {seg.name}
                  </span>
                  <span className={`${seg.textColor} font-black`}>{seg.pct}</span>
                </div>
                <div className="flex items-baseline justify-between text-xs">
                  <span className="font-extrabold text-slate-900">GMV: {seg.gmv}</span>
                  <span className={`${seg.textColor} font-bold`}>HH: {seg.comm}</span>
                </div>
                <div className="w-full bg-slate-200 h-1.5 rounded-full overflow-hidden">
                  <div className={`${seg.color} h-full rounded-full`} style={{ width: seg.pct }}></div>
                </div>
              </div>
            ))}
          </div>

          {/* Thuế GTGT & Phí cổng thanh toán */}
          <div className="p-3 rounded-xl bg-blue-50/70 border border-blue-200 text-xs flex items-center justify-between">
            <div>
              <span className="text-[10px] font-bold text-slate-500 uppercase block">Thuế GTGT &amp; Phí Cổng Payment</span>
              <span className="text-slate-600 text-[11px]">Đã khấu trừ tự động qua VNPay</span>
            </div>
            <strong className="text-rose-600 font-black">{currentPeriod.vatAndFee}</strong>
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
              Danh sách chi tiết từng cơ sở lưu trú trong {currentPeriod.label}: doanh thu phòng, hoa hồng sàn thu và số tiền thực trả (Net Payout)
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
                className="px-2.5 py-1 text-rose-600 hover:bg-rose-50 rounded-xl font-bold transition-colors cursor-pointer"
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
                          className="px-2.5 py-1 rounded-xl bg-blue-50 hover:bg-blue-600 text-blue-700 hover:text-white border border-blue-200 text-xs font-bold transition-colors cursor-pointer"
                        >
                          Xem chi tiết
                        </button>

                        {/* Nút Ký duyệt Payout nếu đang chờ */}
                        {item.status === "pending_w4" && (
                          <button
                            type="button"
                            onClick={() => handleApprovePayout(item)}
                            className="px-2.5 py-1 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-bold shadow-xs transition-colors cursor-pointer"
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
            Hiển thị <strong>{filteredPartners.length}</strong> / <strong>{partners.length}</strong> đối tác khách sạn • {currentPeriod.cycleInfo}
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
              Ghi nhận biến động dòng tiền: thu phí hoa hồng, chi trả Payout đối tác, hoàn tiền khách hủy phòng ({currentPeriod.label})
            </p>
          </div>
          <span className="text-[11px] font-bold text-slate-500">{currentPeriod.transactions.length} giao dịch ghi nhận</span>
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
              {currentPeriod.transactions.map((tx) => (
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
                      className="px-2 py-1 text-blue-600 hover:bg-blue-50 rounded-lg font-bold text-[11px] cursor-pointer"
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
                className="p-1.5 text-slate-400 hover:text-slate-600 rounded-lg hover:bg-slate-100 cursor-pointer"
              >
                ✕
              </button>
            </div>

            {/* Nội dung chi tiết Drawer */}
            <div className="flex-1 overflow-y-auto p-5 space-y-5 text-xs">
              {/* Thẻ trạng thái Payout */}
              <div className="p-4 rounded-2xl bg-blue-50/70 border border-blue-200 space-y-2">
                <div className="flex items-center justify-between">
                  <span className="text-slate-600 font-medium">Trạng thái đối soát ({currentPeriod.label}):</span>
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
                      <div className="font-bold text-slate-900">{formatMoney(Math.round(selectedPartner.totalGmv * 0.4))}</div>
                      <div className="text-blue-600">HH: {formatMoney(Math.round(selectedPartner.commissionAmount * 0.4))}</div>
                    </div>
                  </div>

                  <div className="p-2.5 flex justify-between items-center bg-slate-50">
                    <div>
                      <span className="font-mono font-bold text-blue-700">#BK-2026-9038</span>
                      <div className="text-slate-500">Khách: Lê Phương Thảo • 3 đêm</div>
                    </div>
                    <div className="text-right">
                      <div className="font-bold text-slate-900">{formatMoney(Math.round(selectedPartner.totalGmv * 0.6))}</div>
                      <div className="text-blue-600">HH: {formatMoney(Math.round(selectedPartner.commissionAmount * 0.6))}</div>
                    </div>
                  </div>
                </div>
              </div>
            </div>

            {/* Footer Drawer */}
            <div className="p-4 border-t border-slate-100 flex items-center justify-between gap-2">
              <button
                type="button"
                onClick={() => handleExportPartnerExcel(selectedPartner)}
                className="px-3 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold rounded-xl text-xs transition-colors cursor-pointer flex items-center gap-1.5"
              >
                <span>📥</span>
                <span>Xuất Bảng Kê (.xlsx)</span>
              </button>

              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => setSelectedPartner(null)}
                  className="px-3 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold rounded-xl text-xs cursor-pointer"
                >
                  Đóng
                </button>
                {selectedPartner.status === "pending_w4" && (
                  <button
                    type="button"
                    onClick={() => handleApprovePayout(selectedPartner)}
                    className="px-4 py-2 bg-emerald-600 hover:bg-emerald-700 text-white font-bold rounded-xl text-xs shadow-xs transition-colors cursor-pointer"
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
