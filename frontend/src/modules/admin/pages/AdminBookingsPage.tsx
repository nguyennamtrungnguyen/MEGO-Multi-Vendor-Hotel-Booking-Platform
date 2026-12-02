import React, { useState, useEffect, useMemo } from "react";
import adminApi from "../services/adminApi";
import { toast } from "react-toastify";
import { MOCK_BOOKING_ORDERS } from "../data/adminMockData";
import {
  BookingDetailDrawer,
  type BookingDetailItem,
  BookingInvoiceModal,
  CancelBookingModal,
} from "../components/bookings";
import { exportBookingsToExcel } from "../../../utils/excelExport";

export const AdminBookingsPage: React.FC = () => {
  const [orders, setOrders] = useState<BookingDetailItem[]>([]);
  const [loading, setLoading] = useState<boolean>(true);
  const [refreshing, setRefreshing] = useState<boolean>(false);

  // Search and Filters
  const [search, setSearch] = useState("");
  const [bookingStatusFilter, setBookingStatusFilter] = useState("all");
  const [paymentStatusFilter, setPaymentStatusFilter] = useState("all");
  const [paymentMethodFilter, setPaymentMethodFilter] = useState("all");
  const [hotelFilter, setHotelFilter] = useState("all");
  const [dateRangeFilter, setDateRangeFilter] = useState("all");
  const [checkInDateFilter, setCheckInDateFilter] = useState("");
  const [showAdvancedFilters, setShowAdvancedFilters] = useState(false);

  // Pagination
  const [currentPage, setCurrentPage] = useState(1);
  const pageSize = 10;

  // Selected Booking for Detail / Invoice / Cancel
  const [selectedBooking, setSelectedBooking] = useState<BookingDetailItem | null>(null);
  const [isDetailDrawerOpen, setIsDetailDrawerOpen] = useState(false);
  const [isInvoiceModalOpen, setIsInvoiceModalOpen] = useState(false);
  const [isCancelModalOpen, setIsCancelModalOpen] = useState(false);
  const [cancelSubmitting, setCancelSubmitting] = useState(false);

  // Normalize and load bookings
  const normalizeBooking = (b: any): BookingDetailItem => {
    const rawTotal = typeof b.totalAmount === "number" ? b.totalAmount : 2500000;
    const bStatus = (b.bookingStatus || "CONFIRMED").toUpperCase();
    const pStatus = (b.paymentStatus || "PAID").toUpperCase();

    // Calculate nights if dates present
    let nights = b.numberOfNights || 2;
    if (b.checkIn && b.checkOut) {
      try {
        const d1 = new Date(b.checkIn.includes("/") ? b.checkIn.split("/").reverse().join("-") : b.checkIn);
        const d2 = new Date(b.checkOut.includes("/") ? b.checkOut.split("/").reverse().join("-") : b.checkOut);
        const diff = Math.round((d2.getTime() - d1.getTime()) / (1000 * 60 * 60 * 24));
        if (diff > 0) nights = diff;
      } catch (e) {
        // keep fallback
      }
    }

    const pricePerNight = b.pricePerNight || Math.round(rawTotal / nights);

    return {
      id: String(b.id || b.bookingCode),
      bookingCode: b.bookingCode || `MEGO-BK-${b.id || 1000}`,
      customerName: b.customerName || "Khách hàng MeGo",
      customerPhone: b.customerPhone || "0905 123 456",
      customerEmail: b.customerEmail || "customer@mego.vn",
      guestName: b.guestName || b.customerName || "Khách lưu trú",
      hotelName: b.hotelName || "Khách sạn MeGo Partner",
      hotelAddress: b.hotelAddress || "Việt Nam",
      hotelImageUrl: b.hotelImageUrl || "https://images.unsplash.com/photo-1566073771259-6a8506099945?w=800&auto=format&fit=crop&q=80",
      roomType: b.roomType || "Phòng tiêu chuẩn (Standard)",
      roomNumber: b.roomNumber || "Xếp khi Check-in",
      checkIn: b.checkIn || "28/10/2026",
      checkOut: b.checkOut || "30/10/2026",
      numberOfNights: nights,
      numberOfRooms: b.numberOfRooms || 1,
      numberOfGuests: b.numberOfGuests || 2,
      adults: b.adults || 2,
      children: b.children || 0,
      pricePerNight: pricePerNight,
      taxes: b.taxes !== undefined ? b.taxes : Math.round(rawTotal * 0.08),
      discount: b.discount || 0,
      totalAmount: rawTotal,
      paidAmount: b.paidAmount !== undefined ? b.paidAmount : (pStatus === "PAID" ? rawTotal : 0),
      refundAmount: b.refundAmount !== undefined ? b.refundAmount : (pStatus === "REFUNDED" ? rawTotal : null),
      refundDate: b.refundDate || (pStatus === "REFUNDED" ? "26/10/2026" : null),
      paymentMethod: (b.paymentMethod || "VNPAY").toUpperCase(),
      paymentStatus: pStatus,
      bookingStatus: bStatus,
      channel: b.channel || "MEGO_WEB",
      memberTier: b.memberTier || "Silver Member",
      specialRequest: b.specialRequest || "Không có yêu cầu đặc biệt.",
      cancellationPolicy: b.cancellationPolicy || "Hủy miễn phí trước 48 giờ so với giờ nhận phòng tiêu chuẩn.",
      cancellationReason: b.cancellationReason,
      transactionCode: b.transactionCode || `TXN-${String(b.id || 999).replace(/\D/g, "")}89`,
      createdAt: b.createdAt || "25/10/2026 14:30",
      timeline: b.timeline || [
        {
          id: "1",
          timestamp: b.createdAt || "25/10/2026 14:30",
          actor: "Khách hàng",
          action: "Tạo đơn đặt phòng",
          message: `Khách hàng ${b.customerName || "Khách"} đã đặt phòng qua MeGo Portal.`,
          type: "CREATE",
        },
        {
          id: "2",
          timestamp: b.createdAt || "25/10/2026 14:31",
          actor: `Cổng thanh toán ${(b.paymentMethod || "VNPAY").toUpperCase()}`,
          action: "Giao dịch thanh toán",
          message: `Thanh toán thành công ${rawTotal.toLocaleString("vi-VN")} ₫.`,
          type: "PAYMENT",
        },
        {
          id: "3",
          timestamp: b.createdAt || "25/10/2026 14:35",
          actor: "Hệ thống MeGo",
          action: "Xác nhận đặt phòng",
          message: `Khách sạn ${b.hotelName} đã tiếp nhận phòng và lưu vào quỹ phòng.`,
          type: "CONFIRM",
        },
      ],
    };
  };

  // Parse createdAt ("HH:mm dd/MM/yyyy", "dd/MM/yyyy HH:mm", hoặc ISO) để sắp xếp mới nhất lên đầu
  const parseCreatedAtMs = (raw?: string): number => {
    if (!raw) return 0;
    const s = raw.trim();
    // Format: "HH:mm dd/MM/yyyy" (hoặc "HH:mm:ss dd/MM/yyyy")
    const m1 = s.match(/^(\d{1,2}):(\d{2})(?::(\d{2}))?\s+(\d{1,2})\/(\d{1,2})\/(\d{4})$/);
    if (m1) {
      const [, hh, mm, ss = "0", dd, mo, yyyy] = m1;
      return new Date(Number(yyyy), Number(mo) - 1, Number(dd), Number(hh), Number(mm), Number(ss)).getTime();
    }
    // Format: "dd/MM/yyyy HH:mm" (hoặc "dd/MM/yyyy HH:mm:ss")
    const m2 = s.match(/^(\d{1,2})\/(\d{1,2})\/(\d{4})(?:\s+(\d{1,2}):(\d{2})(?::(\d{2}))?)?$/);
    if (m2) {
      const [, dd, mo, yyyy, hh = "0", mm = "0", ss = "0"] = m2;
      return new Date(Number(yyyy), Number(mo) - 1, Number(dd), Number(hh), Number(mm), Number(ss)).getTime();
    }
    const parsed = Date.parse(s);
    return Number.isNaN(parsed) ? 0 : parsed;
  };

  const sortNewestFirst = (list: BookingDetailItem[]): BookingDetailItem[] => {
    return [...list].sort((a, b) => {
      const timeDiff = parseCreatedAtMs(b.createdAt) - parseCreatedAtMs(a.createdAt);
      if (timeDiff !== 0) return timeDiff;
      const numA = Number(String(a.id).replace(/\D/g, "")) || 0;
      const numB = Number(String(b.id).replace(/\D/g, "")) || 0;
      return numB - numA;
    });
  };

  const loadData = async () => {
    try {
      setLoading(true);
      const res = await adminApi.getBookings();
      if (res && res.length > 0) {
        setOrders(sortNewestFirst(res.map(normalizeBooking)));
      } else {
        setOrders(sortNewestFirst(MOCK_BOOKING_ORDERS.map(normalizeBooking)));
      }
    } catch (err) {
      console.warn("Lỗi tải đơn đặt phòng, fallback mock data:", err);
      setOrders(sortNewestFirst(MOCK_BOOKING_ORDERS.map(normalizeBooking)));
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  };

  useEffect(() => {
    loadData();
  }, []);

  const handleRefresh = () => {
    setRefreshing(true);
    loadData();
    toast.success("Đã làm mới dữ liệu đơn đặt phòng!");
  };

  // Distinct hotel names for filter dropdown
  const hotelOptions = useMemo(() => {
    const names = new Set<string>();
    orders.forEach((o) => {
      if (o.hotelName) names.add(o.hotelName);
    });
    return Array.from(names);
  }, [orders]);

  // Filter logic
  const filteredOrders = useMemo(() => {
    return orders.filter((o) => {
      // Search
      if (search.trim()) {
        const q = search.trim().toLowerCase();
        const matchCode = o.bookingCode.toLowerCase().includes(q);
        const matchCust = o.customerName.toLowerCase().includes(q);
        const matchPhone = o.customerPhone.toLowerCase().includes(q);
        const matchHotel = o.hotelName.toLowerCase().includes(q);
        if (!matchCode && !matchCust && !matchPhone && !matchHotel) return false;
      }

      // Booking Status
      if (bookingStatusFilter !== "all") {
        if (o.bookingStatus.toUpperCase() !== bookingStatusFilter.toUpperCase()) {
          return false;
        }
      }

      // Payment Status
      if (paymentStatusFilter !== "all") {
        if (o.paymentStatus.toUpperCase() !== paymentStatusFilter.toUpperCase()) {
          return false;
        }
      }

      // Payment Method
      if (paymentMethodFilter !== "all") {
        if (!o.paymentMethod.toUpperCase().includes(paymentMethodFilter.toUpperCase())) {
          return false;
        }
      }

      // Hotel
      if (hotelFilter !== "all" && o.hotelName !== hotelFilter) {
        return false;
      }

      // Check-in date
      if (checkInDateFilter) {
        if (!o.checkIn.includes(checkInDateFilter)) {
          return false;
        }
      }

      return true;
    });
  }, [
    orders,
    search,
    bookingStatusFilter,
    paymentStatusFilter,
    paymentMethodFilter,
    hotelFilter,
    checkInDateFilter,
  ]);

  // Reset filters
  const handleResetFilters = () => {
    setSearch("");
    setBookingStatusFilter("all");
    setPaymentStatusFilter("all");
    setPaymentMethodFilter("all");
    setHotelFilter("all");
    setDateRangeFilter("all");
    setCheckInDateFilter("");
  };

  const hasActiveFilters =
    search ||
    bookingStatusFilter !== "all" ||
    paymentStatusFilter !== "all" ||
    paymentMethodFilter !== "all" ||
    hotelFilter !== "all" ||
    dateRangeFilter !== "all" ||
    checkInDateFilter;

  // Pagination calculation
  const totalPages = Math.ceil(filteredOrders.length / pageSize) || 1;
  const paginatedOrders = useMemo(() => {
    const start = (currentPage - 1) * pageSize;
    return filteredOrders.slice(start, start + pageSize);
  }, [filteredOrders, currentPage]);

  // KPI Statistics Calculation
  const stats = useMemo(() => {
    let pendingCount = 0;
    let confirmedCount = 0;
    let cancelledCount = 0;
    let totalRevenue = 0;

    orders.forEach((o) => {
      const bs = o.bookingStatus.toUpperCase();
      if (bs === "PENDING" || bs === "PENDING_PAYMENT") pendingCount++;
      else if (bs === "CONFIRMED" || bs === "COMPLETED" || bs === "CHECKED_IN") confirmedCount++;
      else if (bs === "CANCELLED") cancelledCount++;

      if (o.paymentStatus.toUpperCase() === "PAID") {
        totalRevenue += o.totalAmount;
      }
    });

    const formatVndShort = (val: number) => {
      if (val >= 1_000_000_000) {
        return (val / 1_000_000_000).toFixed(2).replace(".", ",") + " tỷ ₫";
      }
      if (val >= 1_000_000) {
        return (val / 1_000_000).toFixed(2).replace(".", ",") + " tr ₫";
      }
      return val.toLocaleString("vi-VN") + " ₫";
    };

    return {
      totalBookings: orders.length.toLocaleString("vi-VN"),
      pendingBookings: pendingCount.toLocaleString("vi-VN"),
      confirmedBookings: confirmedCount.toLocaleString("vi-VN"),
      cancelledBookings: cancelledCount.toLocaleString("vi-VN"),
      totalRevenueVND: formatVndShort(totalRevenue),
      realCount: orders.length,
      realRevenue: totalRevenue,
    };
  }, [orders]);

  // Format VND helper
  const formatCurrency = (val: number) => val.toLocaleString("vi-VN") + " ₫";

  // Actions
  const handleOpenDetail = (booking: BookingDetailItem) => {
    setSelectedBooking(booking);
    setIsDetailDrawerOpen(true);
  };

  const handleOpenInvoice = (booking: BookingDetailItem) => {
    setSelectedBooking(booking);
    setIsInvoiceModalOpen(true);
  };

  const handleOpenCancel = (booking: BookingDetailItem) => {
    setSelectedBooking(booking);
    setIsCancelModalOpen(true);
  };

  const handleConfirmCancel = async (
    bookingCode: string,
    reason: string,
    refund: boolean
  ) => {
    try {
      setCancelSubmitting(true);
      await adminApi.updateBookingStatus(bookingCode, "CANCELLED", reason);

      setOrders((prev) =>
        prev.map((o) =>
          o.bookingCode === bookingCode
            ? {
                ...o,
                bookingStatus: "CANCELLED",
                paymentStatus: refund ? "REFUNDED" : o.paymentStatus,
                cancellationReason: reason,
                refundAmount: refund ? o.totalAmount : null,
                refundDate: refund ? "Hôm nay" : null,
              }
            : o
        )
      );

      if (selectedBooking && selectedBooking.bookingCode === bookingCode) {
        setSelectedBooking((prev) =>
          prev
            ? {
                ...prev,
                bookingStatus: "CANCELLED",
                paymentStatus: refund ? "REFUNDED" : prev.paymentStatus,
                cancellationReason: reason,
                refundAmount: refund ? prev.totalAmount : null,
                refundDate: refund ? "Hôm nay" : null,
              }
            : null
        );
      }

      toast.success(`Đã hủy thành công đơn đặt phòng "${bookingCode}".`);
      setIsCancelModalOpen(false);
    } catch (err) {
      toast.error("Không thể hủy đơn đặt phòng. Vui lòng thử lại!");
    } finally {
      setCancelSubmitting(false);
    }
  };

  // Helper Badges for Table (Synchronized with Customer & Partner modules)
  const renderBookingStatusBadge = (st: string) => {
    const s = st.toUpperCase();
    if (s === "CONFIRMED") {
      return (
        <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[10px] font-bold bg-blue-50 text-blue-700 border border-blue-200">
          <span className="w-1.5 h-1.5 rounded-full bg-blue-500" />
          Đã xác nhận
        </span>
      );
    }
    if (s === "CHECKED_IN") {
      return (
        <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[10px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">
          <span className="w-1.5 h-1.5 rounded-full bg-emerald-500" />
          Đang lưu trú
        </span>
      );
    }
    if (s === "PENDING" || s === "PENDING_PAYMENT") {
      return (
        <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[10px] font-bold bg-amber-50 text-amber-800 border border-amber-200">
          <span className="w-1.5 h-1.5 rounded-full bg-amber-500" />
          Chờ thanh toán
        </span>
      );
    }
    if (s === "COMPLETED") {
      return (
        <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700 border border-slate-300">
          <span className="w-1.5 h-1.5 rounded-full bg-slate-500" />
          Đã hoàn tất
        </span>
      );
    }
    if (s === "NO_SHOW") {
      return (
        <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[10px] font-bold bg-rose-100 text-rose-800 border border-rose-300">
          <span className="w-1.5 h-1.5 rounded-full bg-rose-500" />
          No-show
        </span>
      );
    }
    return (
      <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[10px] font-bold bg-red-50 text-red-700 border border-red-200">
        <span className="w-1.5 h-1.5 rounded-full bg-red-500" />
        Đã hủy
      </span>
    );
  };

  const renderPaymentBadge = (method: string, st: string) => {
    const s = st.toUpperCase();
    let badgeCls = "bg-slate-100 text-slate-700 border-slate-200";
    let label = st;

    if (s === "PAID" || s === "SUCCESS") {
      badgeCls = "bg-emerald-50 text-emerald-700 border-emerald-200";
      label = "Đã thanh toán";
    } else if (s === "UNPAID" || s === "PENDING_PAYMENT") {
      badgeCls = "bg-slate-100 text-slate-700 border-slate-200";
      label = "Chưa thanh toán";
    } else if (s === "PROCESSING" || s === "PENDING") {
      badgeCls = "bg-amber-50 text-amber-800 border-amber-200";
      label = "Đang xử lý";
    } else if (s === "REFUNDING") {
      badgeCls = "bg-amber-50 text-amber-800 border-amber-200";
      label = "Chờ hoàn tiền";
    } else if (s === "REFUNDED") {
      badgeCls = "bg-purple-50 text-purple-700 border-purple-200";
      label = "Đã hoàn tiền";
    } else if (s === "PARTIALLY_REFUNDED") {
      badgeCls = "bg-indigo-50 text-indigo-700 border-indigo-200";
      label = "Hoàn một phần";
    } else if (s === "FAILED") {
      badgeCls = "bg-rose-50 text-rose-700 border-rose-200";
      label = "Thất bại";
    }

    return (
      <div className="space-y-1">
        <div className="text-[11px] font-bold text-slate-800 truncate">{method}</div>
        <span
          className={`inline-block px-2 py-0.5 rounded-md text-[10px] font-bold border ${badgeCls}`}
        >
          {label}
        </span>
      </div>
    );
  };

  // Export trực tiếp file Excel (.xlsx) 1-click đồng bộ với toàn hệ thống
  const handleExportBookings = async () => {
    try {
      if (filteredOrders.length === 0) {
        toast.warning("Không có đơn đặt phòng nào phù hợp để xuất báo cáo!");
        return;
      }
      const todayStr = new Date().toISOString().slice(0, 10).replace(/-/g, "");
      const isFiltered = filteredOrders.length !== orders.length;
      const scopeLabel = isFiltered
        ? `Bộ lọc hiện tại (${filteredOrders.length} / ${orders.length} đơn)`
        : `Tất cả đơn hệ thống (${orders.length} đơn)`;

      const success = await exportBookingsToExcel({
        orders: filteredOrders as any,
        scopeLabel,
        suggestedFileName: `Bao_Cao_Don_Dat_Phong_MeGo_${todayStr}`,
        saveLocation: "downloads",
      });

      if (success) {
        toast.success(`Đã xuất báo cáo Excel (.xlsx) danh sách ${filteredOrders.length} đơn đặt phòng thành công!`);
      }
    } catch (err) {
      console.error("Lỗi xuất file Excel đơn đặt phòng:", err);
      toast.error("Không thể xuất báo cáo Excel lúc này.");
    }
  };

  return (
    <div className="space-y-6">
      {/* ── HEADER ──────────────────────────────────────────────────────────── */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-2 border-b border-slate-200/80">
        <div>
          <div className="flex items-center gap-2.5">
            <h1 className="text-xl sm:text-2xl font-black text-slate-900 tracking-tight">
              Quản lý Đơn đặt phòng Toàn sàn
            </h1>
            <span className="text-xs font-bold px-2.5 py-0.5 rounded-full bg-blue-50 text-blue-700 border border-blue-200">
              Booking Engine 2026
            </span>
          </div>
          <p className="text-xs text-slate-500 mt-1">
            Theo dõi tình trạng đặt phòng, luồng thanh toán đa cổng, điều phối hoàn tiền và xử lý khiếu nại giữa khách &amp; đối tác.
          </p>
        </div>

        <div className="flex items-center gap-2.5 self-start sm:self-auto">
          <button
            type="button"
            onClick={handleExportBookings}
            className="px-3.5 py-2 bg-white hover:bg-slate-50 text-slate-700 border border-slate-200 text-xs font-bold rounded-xl shadow-2xs transition-colors flex items-center gap-1.5 cursor-pointer"
            title="Tải file báo cáo Microsoft Excel (.xlsx) chuẩn về máy"
          >
            <span>📥</span>
            <span>Xuất báo cáo (.xlsx)</span>
          </button>
          <button
            type="button"
            onClick={handleRefresh}
            disabled={refreshing}
            className="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold rounded-xl shadow-xs transition-colors flex items-center gap-1.5 cursor-pointer disabled:opacity-50"
            title="Làm mới dữ liệu từ server"
          >
            <span className={refreshing ? "animate-spin" : ""}>🔄</span>
            <span>{refreshing ? "Đang tải..." : "Làm mới dữ liệu"}</span>
          </button>
        </div>
      </div>

      {/* ── PHẦN A: 5 THẺ THỐNG KÊ (KPIS) ───────────────────────────────────── */}
      <div className="grid grid-cols-2 lg:grid-cols-5 gap-4">
        {/* 1. Tổng đơn đặt phòng */}
        <div
          onClick={() => setBookingStatusFilter("all")}
          className={`p-4 rounded-2xl border transition-all cursor-pointer shadow-2xs ${
            bookingStatusFilter === "all"
              ? "bg-blue-50/70 border-blue-300 ring-2 ring-blue-500/20"
              : "bg-white border-slate-200/80 hover:border-blue-200"
          }`}
        >
          <div className="flex items-center justify-between">
            <span className="text-[11px] font-bold text-slate-400 uppercase tracking-wider">
              Tổng đơn đặt phòng
            </span>
            <span className="w-7 h-7 rounded-xl bg-blue-100 text-blue-700 flex items-center justify-center text-xs font-bold">
              📋
            </span>
          </div>
          <div className="text-2xl font-black text-slate-900 mt-2">
            {stats.totalBookings}
          </div>
          <div className="text-[11px] text-slate-500 mt-0.5">Tất cả đơn trên hệ thống</div>
        </div>

        {/* 2. Chờ xác nhận */}
        <div
          onClick={() => setBookingStatusFilter("PENDING")}
          className={`p-4 rounded-2xl border transition-all cursor-pointer shadow-2xs ${
            bookingStatusFilter === "PENDING"
              ? "bg-amber-50/70 border-amber-300 ring-2 ring-amber-500/20"
              : "bg-white border-slate-200/80 hover:border-amber-200"
          }`}
        >
          <div className="flex items-center justify-between">
            <span className="text-[11px] font-bold text-amber-800 uppercase tracking-wider">
              Chờ xác nhận
            </span>
            <span className="w-7 h-7 rounded-xl bg-amber-100 text-amber-800 flex items-center justify-center text-xs font-bold">
              ⏳
            </span>
          </div>
          <div className="text-2xl font-black text-amber-800 mt-2">
            {stats.pendingBookings}
          </div>
          <div className="text-[11px] text-amber-700/80 mt-0.5">Đang chờ xử lý</div>
        </div>

        {/* 3. Đã xác nhận */}
        <div
          onClick={() => setBookingStatusFilter("CONFIRMED")}
          className={`p-4 rounded-2xl border transition-all cursor-pointer shadow-2xs ${
            bookingStatusFilter === "CONFIRMED"
              ? "bg-emerald-50/70 border-emerald-300 ring-2 ring-emerald-500/20"
              : "bg-white border-slate-200/80 hover:border-emerald-200"
          }`}
        >
          <div className="flex items-center justify-between">
            <span className="text-[11px] font-bold text-emerald-800 uppercase tracking-wider">
              Đã xác nhận
            </span>
            <span className="w-7 h-7 rounded-xl bg-emerald-100 text-emerald-700 flex items-center justify-center text-xs font-bold">
              ✓
            </span>
          </div>
          <div className="text-2xl font-black text-emerald-800 mt-2">
            {stats.confirmedBookings}
          </div>
          <div className="text-[11px] text-emerald-700/80 mt-0.5">Đơn hợp lệ</div>
        </div>

        {/* 4. Đã hủy */}
        <div
          onClick={() => setBookingStatusFilter("CANCELLED")}
          className={`p-4 rounded-2xl border transition-all cursor-pointer shadow-2xs ${
            bookingStatusFilter === "CANCELLED"
              ? "bg-rose-50/70 border-rose-300 ring-2 ring-rose-500/20"
              : "bg-white border-slate-200/80 hover:border-rose-200"
          }`}
        >
          <div className="flex items-center justify-between">
            <span className="text-[11px] font-bold text-rose-800 uppercase tracking-wider">
              Đã hủy
            </span>
            <span className="w-7 h-7 rounded-xl bg-rose-100 text-rose-700 flex items-center justify-center text-xs font-bold">
              ✕
            </span>
          </div>
          <div className="text-2xl font-black text-rose-800 mt-2">
            {stats.cancelledBookings}
          </div>
          <div className="text-[11px] text-rose-700/80 mt-0.5">Đơn đã bị hủy</div>
        </div>

        {/* 5. Tổng giá trị đơn đặt phòng */}
        <div className="col-span-2 lg:col-span-1 p-4 rounded-2xl border border-slate-200/80 bg-linear-to-br from-white to-purple-50/30 shadow-2xs">
          <div className="flex items-center justify-between">
            <span className="text-[11px] font-bold text-purple-700 uppercase tracking-wider">
              Tổng giá trị đơn
            </span>
            <span className="w-7 h-7 rounded-xl bg-purple-100 text-purple-700 flex items-center justify-center text-xs font-bold">
              💰
            </span>
          </div>
          <div className="text-2xl font-black text-purple-900 mt-2">
            {stats.totalRevenueVND}
          </div>
          <div className="text-[11px] text-slate-500 mt-0.5">Tổng giá trị giao dịch hệ thống</div>
        </div>
      </div>

      {/* ── PHẦN B: BỘ LỌC NÂNG CAO ─────────────────────────────────────────── */}
      <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-4 space-y-3 text-xs">
        {/* Basic filter bar */}
        <div className="flex flex-col lg:flex-row items-stretch lg:items-center justify-between gap-3">
          {/* Search box */}
          <div className="relative flex-1">
            <span className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none text-slate-400">
              🔍
            </span>
            <input
              type="text"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setCurrentPage(1);
              }}
              placeholder="Tìm theo mã đơn MEGO-, tên khách hàng, số điện thoại, tên khách sạn..."
              className="w-full pl-9 pr-4 py-2 bg-slate-50 border border-slate-200 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-500/20 text-slate-800 placeholder-slate-400 text-xs"
            />
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {/* Filter by Booking Status */}
            <select
              value={bookingStatusFilter}
              onChange={(e) => {
                setBookingStatusFilter(e.target.value);
                setCurrentPage(1);
              }}
              aria-label="Lọc theo trạng thái đặt phòng"
              className="px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl font-bold text-slate-700 focus:outline-none"
            >
              <option value="all">Tất cả trạng thái đơn</option>
              <option value="PENDING">Chờ xác nhận</option>
              <option value="CONFIRMED">Đã xác nhận</option>
              <option value="COMPLETED">Hoàn tất lưu trú</option>
              <option value="CANCELLED">Đã hủy</option>
            </select>

            {/* Filter by Payment Status (Tách biệt hoàn toàn) */}
            <select
              value={paymentStatusFilter}
              onChange={(e) => {
                setPaymentStatusFilter(e.target.value);
                setCurrentPage(1);
              }}
              aria-label="Lọc theo trạng thái thanh toán"
              className="px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl font-bold text-slate-700 focus:outline-none"
            >
              <option value="all">Tất cả trạng thái thanh toán</option>
              <option value="UNPAID">Chưa thanh toán</option>
              <option value="PROCESSING">Đang xử lý</option>
              <option value="PAID">Đã thanh toán</option>
              <option value="REFUNDED">Đã hoàn tiền</option>
              <option value="FAILED">Thất bại</option>
            </select>

            {/* Toggle Advanced Filters Button */}
            <button
              type="button"
              onClick={() => setShowAdvancedFilters(!showAdvancedFilters)}
              className={`px-3.5 py-2 rounded-xl border text-xs font-bold transition-all flex items-center gap-1.5 cursor-pointer ${
                showAdvancedFilters || hasActiveFilters
                  ? "bg-blue-50 border-blue-300 text-blue-700 shadow-2xs"
                  : "bg-slate-50 border-slate-200 text-slate-700 hover:bg-slate-100"
              }`}
            >
              <span>⚙️</span>
              <span>Bộ lọc nâng cao</span>
              {showAdvancedFilters ? "▲" : "▼"}
            </button>

            {/* Reset Filter Button */}
            {hasActiveFilters && (
              <button
                type="button"
                onClick={handleResetFilters}
                className="px-3 py-2 rounded-xl text-rose-600 hover:bg-rose-50 border border-rose-200 font-bold transition-colors cursor-pointer text-xs"
                title="Xóa tất cả các bộ lọc đang chọn"
              >
                ✕ Xóa lọc
              </button>
            )}
          </div>
        </div>

        {/* Collapsible Advanced Filters Panel */}
        {showAdvancedFilters && (
          <div className="pt-3 border-t border-slate-100 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3 animate-in fade-in duration-150">
            {/* 1. Lọc theo Khách sạn */}
            <div>
              <label className="block text-[11px] font-bold text-slate-500 mb-1">
                Lọc theo Khách sạn:
              </label>
              <select
                value={hotelFilter}
                onChange={(e) => {
                  setHotelFilter(e.target.value);
                  setCurrentPage(1);
                }}
                className="w-full px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl font-medium text-slate-700 focus:outline-none"
              >
                <option value="all">Tất cả khách sạn</option>
                {hotelOptions.map((h) => (
                  <option key={h} value={h}>
                    {h}
                  </option>
                ))}
              </select>
            </div>

            {/* 2. Lọc theo Phương thức thanh toán */}
            <div>
              <label className="block text-[11px] font-bold text-slate-500 mb-1">
                Phương thức thanh toán:
              </label>
              <select
                value={paymentMethodFilter}
                onChange={(e) => {
                  setPaymentMethodFilter(e.target.value);
                  setCurrentPage(1);
                }}
                className="w-full px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl font-medium text-slate-700 focus:outline-none"
              >
                <option value="all">Tất cả phương thức</option>
                <option value="VNPAY">VNPAY QR Gateway</option>
                <option value="MOMO">Ví MoMo</option>
                <option value="STRIPE">Thẻ quốc tế / Stripe</option>
                <option value="HOTEL">Thanh toán tại khách sạn</option>
              </select>
            </div>

            {/* 3. Lọc theo Ngày nhận phòng */}
            <div>
              <label className="block text-[11px] font-bold text-slate-500 mb-1">
                Ngày nhận phòng (Check-in):
              </label>
              <input
                type="text"
                placeholder="VD: 28/10 hoặc 2026-10"
                value={checkInDateFilter}
                onChange={(e) => {
                  setCheckInDateFilter(e.target.value);
                  setCurrentPage(1);
                }}
                className="w-full px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl font-medium text-slate-700 focus:outline-none"
              />
            </div>

            {/* 4. Khoảng thời gian đặt */}
            <div>
              <label className="block text-[11px] font-bold text-slate-500 mb-1">
                Khoảng thời gian đặt:
              </label>
              <select
                value={dateRangeFilter}
                onChange={(e) => {
                  setDateRangeFilter(e.target.value);
                  setCurrentPage(1);
                }}
                className="w-full px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl font-medium text-slate-700 focus:outline-none"
              >
                <option value="all">Toàn bộ thời gian</option>
                <option value="today">Hôm nay</option>
                <option value="last7days">7 ngày gần nhất</option>
                <option value="last30days">30 ngày gần nhất</option>
                <option value="thisMonth">Tháng này (10/2026)</option>
              </select>
            </div>
          </div>
        )}
      </div>

      {/* ── PHẦN C: BẢNG DANH SÁCH ĐƠN ĐẶT PHÒNG ──────────────────────────── */}
      <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs overflow-hidden">
        {loading ? (
          <div className="py-20 text-center space-y-3">
            <div className="w-10 h-10 border-4 border-blue-600/30 border-t-blue-600 rounded-full animate-spin mx-auto" />
            <p className="text-xs font-bold text-slate-500">Đang đồng bộ dữ liệu đơn đặt phòng...</p>
          </div>
        ) : filteredOrders.length === 0 ? (
          <div className="py-20 text-center space-y-3">
            <div className="w-14 h-14 rounded-full bg-slate-100 text-slate-400 flex items-center justify-center text-2xl mx-auto">
              📭
            </div>
            <h3 className="text-sm font-bold text-slate-700">Không tìm thấy đơn đặt phòng nào</h3>
            <p className="text-xs text-slate-400 max-w-sm mx-auto">
              Không có dữ liệu phù hợp với điều kiện tìm kiếm hoặc bộ lọc hiện tại.
            </p>
            {hasActiveFilters && (
              <button
                type="button"
                onClick={handleResetFilters}
                className="px-4 py-2 bg-blue-50 text-blue-600 font-bold rounded-xl text-xs hover:bg-blue-100 transition-colors cursor-pointer"
              >
                Xóa tất cả bộ lọc
              </button>
            )}
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-slate-50/80 border-b border-slate-200/80 text-[11px] font-bold text-slate-400 uppercase tracking-wider">
                <tr>
                  <th className="py-3.5 px-4 font-semibold">Mã đơn</th>
                  <th className="py-3.5 px-4 font-semibold">Khách hàng</th>
                  <th className="py-3.5 px-4 font-semibold">Khách sạn &amp; Loại phòng</th>
                  <th className="py-3.5 px-4 font-semibold">Thời gian lưu trú</th>
                  <th className="py-3.5 px-4 font-semibold text-center">Số khách</th>
                  <th className="py-3.5 px-4 font-semibold text-right">Tổng tiền</th>
                  <th className="py-3.5 px-4 font-semibold">Thanh toán</th>
                  <th className="py-3.5 px-4 font-semibold">Trạng thái</th>
                  <th className="py-3.5 px-4 text-right font-semibold">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {paginatedOrders.map((item) => (
                  <tr
                    key={item.id}
                    className="hover:bg-slate-50/80 transition-colors group"
                  >
                    {/* Cột 1: Mã đơn */}
                    <td className="py-3.5 px-4">
                      <div
                        onClick={() => handleOpenDetail(item)}
                        className="font-mono font-bold text-blue-700 hover:underline cursor-pointer"
                      >
                        {item.bookingCode}
                      </div>
                      <div className="text-[10px] text-slate-400 font-sans mt-0.5">
                        {item.createdAt}
                      </div>
                    </td>

                    {/* Cột 2: Khách hàng */}
                    <td className="py-3.5 px-4">
                      <div className="font-bold text-slate-900">{item.customerName}</div>
                      <div className="text-[11px] text-slate-500 font-mono mt-0.5">
                        {item.customerPhone}
                      </div>
                    </td>

                    {/* Cột 3: Khách sạn */}
                    <td className="py-3.5 px-4 max-w-xs">
                      <div className="font-bold text-slate-800 truncate" title={item.hotelName}>
                        {item.hotelName}
                      </div>
                      <div className="text-[11px] text-slate-500 truncate" title={item.roomType}>
                        {item.roomType}
                      </div>
                    </td>

                    {/* Cột 4: Thời gian lưu trú */}
                    <td className="py-3.5 px-4 whitespace-nowrap">
                      <div className="font-medium text-slate-800">
                        {item.checkIn} → {item.checkOut}
                      </div>
                      <div className="text-[10px] text-slate-500 mt-0.5">
                        <span className="font-bold text-blue-700">
                          {item.numberOfNights || 1} đêm
                        </span>
                        {" • "}
                        <span>{item.numberOfRooms || 1} phòng</span>
                      </div>
                    </td>

                    {/* Cột 5: Số khách */}
                    <td className="py-3.5 px-4 text-center whitespace-nowrap">
                      <span className="px-2.5 py-1 rounded-lg bg-slate-100 font-bold text-slate-700 text-[11px]">
                        {item.adults || 2} Lớn {item.children ? `• ${item.children} Nhỏ` : ""}
                      </span>
                    </td>

                    {/* Cột 6: Tổng tiền */}
                    <td className="py-3.5 px-4 text-right whitespace-nowrap">
                      <div className="font-black text-slate-900 text-sm">
                        {formatCurrency(item.totalAmount)}
                      </div>
                      {item.refundAmount ? (
                        <div className="text-[10px] text-purple-600 font-bold mt-0.5">
                          Đã hoàn {formatCurrency(item.refundAmount)}
                        </div>
                      ) : null}
                    </td>

                    {/* Cột 7: Thanh toán */}
                    <td className="py-3.5 px-4 whitespace-nowrap">
                      {renderPaymentBadge(item.paymentMethod, item.paymentStatus)}
                    </td>

                    {/* Cột 8: Trạng thái */}
                    <td className="py-3.5 px-4 whitespace-nowrap">
                      {renderBookingStatusBadge(item.bookingStatus)}
                    </td>

                    {/* Cột 9: Thao tác */}
                    <td className="py-3.5 px-4 text-right whitespace-nowrap">
                      <div className="flex items-center justify-end gap-1.5">
                        {/* Nút Xem chi tiết */}
                        <button
                          type="button"
                          onClick={() => handleOpenDetail(item)}
                          className="px-2.5 py-1.5 bg-blue-50 hover:bg-blue-100 text-blue-700 font-bold rounded-lg transition-colors cursor-pointer text-xs"
                          title="Xem chi tiết 5 phần của đơn đặt phòng"
                        >
                          Chi tiết
                        </button>

                        {/* Nút Hóa đơn */}
                        <button
                          type="button"
                          onClick={() => handleOpenInvoice(item)}
                          className="px-2.5 py-1.5 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold rounded-lg transition-colors cursor-pointer text-xs"
                          title="Xem hóa đơn và in phiếu đặt phòng"
                        >
                          Hóa đơn
                        </button>

                        {/* Nút Hủy đơn */}
                        {item.bookingStatus.toUpperCase() !== "CANCELLED" &&
                          item.bookingStatus.toUpperCase() !== "COMPLETED" && (
                            <button
                              type="button"
                              onClick={() => handleOpenCancel(item)}
                              className="px-2 py-1.5 text-rose-600 hover:bg-rose-50 border border-rose-200 font-bold rounded-lg transition-colors cursor-pointer text-xs"
                              title="Hủy đơn đặt phòng này"
                            >
                              Hủy
                            </button>
                          )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {/* ── PHÂN TRANG (PAGINATION) ───────────────────────────────────────── */}
        {!loading && filteredOrders.length > 0 && (
          <div className="p-4 border-t border-slate-200/80 bg-slate-50/50 flex flex-col sm:flex-row items-center justify-between gap-3 text-xs">
            <span className="text-slate-500 font-medium">
              Hiển thị{" "}
              <strong>
                {(currentPage - 1) * pageSize + 1} -{" "}
                {Math.min(currentPage * pageSize, filteredOrders.length)}
              </strong>{" "}
              trong tổng số <strong>{filteredOrders.length}</strong> đơn phù hợp
            </span>

            <div className="flex items-center gap-1.5">
              <button
                type="button"
                onClick={() => setCurrentPage((p) => Math.max(1, p - 1))}
                disabled={currentPage === 1}
                className="px-3 py-1.5 rounded-lg border border-slate-200 bg-white font-bold text-slate-700 hover:bg-slate-100 disabled:opacity-50 cursor-pointer"
              >
                ← Trước
              </button>
              {Array.from({ length: totalPages }, (_, i) => i + 1)
                .slice(Math.max(0, currentPage - 3), currentPage + 2)
                .map((page) => (
                  <button
                    key={page}
                    type="button"
                    onClick={() => setCurrentPage(page)}
                    className={`w-8 h-8 rounded-lg font-bold text-xs transition-colors cursor-pointer ${
                      currentPage === page
                        ? "bg-blue-600 text-white shadow-2xs"
                        : "bg-white border border-slate-200 text-slate-700 hover:bg-slate-100"
                    }`}
                  >
                    {page}
                  </button>
                ))}
              <button
                type="button"
                onClick={() => setCurrentPage((p) => Math.min(totalPages, p + 1))}
                disabled={currentPage === totalPages}
                className="px-3 py-1.5 rounded-lg border border-slate-200 bg-white font-bold text-slate-700 hover:bg-slate-100 disabled:opacity-50 cursor-pointer"
              >
                Sau →
              </button>
            </div>
          </div>
        )}
      </div>

      {/* ── MODAL CHI TIẾT ĐƠN 5 PHẦN (DRAWER) ──────────────────────────────── */}
      <BookingDetailDrawer
        isOpen={isDetailDrawerOpen}
        onClose={() => setIsDetailDrawerOpen(false)}
        booking={selectedBooking}
        onOpenInvoice={(b) => {
          setIsDetailDrawerOpen(false);
          handleOpenInvoice(b);
        }}
        onCancelBooking={(b) => {
          setIsDetailDrawerOpen(false);
          handleOpenCancel(b);
        }}
      />

      {/* ── MODAL HÓA ĐƠN ĐIỆN TỬ (INVOICE VOUCHER) ────────────────────────── */}
      <BookingInvoiceModal
        isOpen={isInvoiceModalOpen}
        onClose={() => setIsInvoiceModalOpen(false)}
        booking={selectedBooking}
      />

      {/* ── MODAL HỦY ĐƠN ĐẶT PHÒNG CÓ KIỂM SOÁT ĐIỀU KIỆN ─────────────────── */}
      <CancelBookingModal
        isOpen={isCancelModalOpen}
        onClose={() => setIsCancelModalOpen(false)}
        booking={selectedBooking}
        onConfirm={handleConfirmCancel}
        submitting={cancelSubmitting}
      />
    </div>
  );
};

export default AdminBookingsPage;
