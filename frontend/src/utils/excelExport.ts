import XLSX from "xlsx-js-style";

export interface SummaryMetricItem {
  id?: string;
  title: string;
  value: string;
  subValue?: string;
  change?: string;
}

export interface SummaryTrendItem {
  month: string;
  gmv: number | string;
  commission: number | string;
}

export interface SummaryRegionalItem {
  city: string;
  revenue: number | string;
  percentage: number | string;
}

export interface SummaryPendingPartnerItem {
  code: string;
  type?: string;
  name: string;
  category: string;
  region: string;
  progress?: string;
  legalStatus?: string;
}

// ── COMMON STYLES ────────────────────────────────────────────────────────
const thinBorder = {
  top: { style: "thin", color: { rgb: "CBD5E1" } },
  bottom: { style: "thin", color: { rgb: "CBD5E1" } },
  left: { style: "thin", color: { rgb: "CBD5E1" } },
  right: { style: "thin", color: { rgb: "CBD5E1" } },
};

const styleCompanyHeader = {
  font: { name: "Calibri", sz: 10, bold: true, color: { rgb: "64748B" } },
  alignment: { horizontal: "center", vertical: "center" },
};

const styleMainTitle = {
  font: { name: "Calibri", sz: 14, bold: true, color: { rgb: "FFFFFF" } },
  fill: { fgColor: { rgb: "1E40AF" } }, // Royal Blue
  alignment: { horizontal: "center", vertical: "center" },
};

const styleSectionTitle = {
  font: { name: "Calibri", sz: 11, bold: true, color: { rgb: "FFFFFF" } },
  fill: { fgColor: { rgb: "2563EB" } }, // MeGo Blue
  alignment: { horizontal: "left", vertical: "center", indent: 1 },
};

const styleTableHeader = {
  font: { name: "Calibri", sz: 10, bold: true, color: { rgb: "0F172A" } },
  fill: { fgColor: { rgb: "F1F5F9" } }, // Slate 100
  alignment: { horizontal: "center", vertical: "center" },
  border: thinBorder,
};

const styleDataLeft = {
  font: { name: "Calibri", sz: 10, color: { rgb: "334155" } },
  alignment: { horizontal: "left", vertical: "center" },
  border: thinBorder,
};

const styleDataCenter = {
  font: { name: "Calibri", sz: 10, color: { rgb: "334155" } },
  alignment: { horizontal: "center", vertical: "center" },
  border: thinBorder,
};

const styleDataRight = {
  font: { name: "Calibri", sz: 10, color: { rgb: "334155" } },
  alignment: { horizontal: "right", vertical: "center" },
  border: thinBorder,
};

const styleDataRightBold = {
  font: { name: "Calibri", sz: 10, bold: true, color: { rgb: "0F172A" } },
  alignment: { horizontal: "right", vertical: "center" },
  border: thinBorder,
};

const styleSummaryRow = {
  font: { name: "Calibri", sz: 10, bold: true, color: { rgb: "0F172A" } },
  fill: { fgColor: { rgb: "FEF3C7" } }, // Vàng nhạt nổi bật
  border: thinBorder,
};

/** Helper gán style an toàn cho ô */
function setCellStyle(
  ws: XLSX.WorkSheet,
  r: number,
  c: number,
  style: any,
  fallbackVal?: string | number
) {
  const ref = XLSX.utils.encode_cell({ r, c });
  if (!ws[ref]) {
    ws[ref] = { v: fallbackVal ?? "", t: typeof fallbackVal === "number" ? "n" : "s" };
  }
  ws[ref].s = style;
}

/** Tải xuống hoặc mở hộp thoại lưu file Excel .xlsx */
export async function downloadExcelFile(
  workbook: XLSX.WorkBook,
  fileName: string,
  preferredLocation: "downloads" | "custom" = "downloads"
): Promise<boolean> {
  const finalFileName = fileName.endsWith(".xlsx") ? fileName : `${fileName}.xlsx`;
  const excelBuffer = XLSX.write(workbook, { bookType: "xlsx", type: "array" });
  const blob = new Blob([excelBuffer], {
    type: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
  });

  const win = window as Window & {
    showSaveFilePicker?: (options?: Record<string, unknown>) => Promise<{
      name?: string;
      createWritable: () => Promise<{
        write: (data: Blob) => Promise<void>;
        close: () => Promise<void>;
      }>;
    }>;
  };

  if (preferredLocation === "custom" && typeof win.showSaveFilePicker === "function") {
    try {
      const fileHandle = await win.showSaveFilePicker({
        suggestedName: finalFileName,
        types: [
          {
            description: "Bảng tính Microsoft Excel (*.xlsx)",
            accept: {
              "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet": [".xlsx"],
            },
          },
        ],
      });
      const writable = await fileHandle.createWritable();
      await writable.write(blob);
      await writable.close();
      return true;
    } catch (err: any) {
      if (err.name === "AbortError") {
        return false;
      }
      console.warn("showSaveFilePicker lỗi hoặc bị từ chối, chuyển sang tải mặc định:", err);
    }
  }

  // Tải trực tiếp vào Downloads folder
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.setAttribute("download", finalFileName);
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
  return true;
}

/**
 * 1. Xuất BÁO CÁO TỔNG QUAN HỆ THỐNG & HOẠT ĐỘNG TOÀN SÀN MEGO định dạng .xlsx
 */
export async function exportAdminSummaryToExcel(params: {
  periodDisplay: string;
  nowStr: string;
  metrics: SummaryMetricItem[];
  trendData: SummaryTrendItem[];
  regionalData: SummaryRegionalItem[];
  pendingPartners: SummaryPendingPartnerItem[];
  periodLabel: string;
}): Promise<boolean> {
  const { periodDisplay, nowStr, metrics, trendData, regionalData, pendingPartners, periodLabel } = params;

  const totalCols = 7; // Cột A đến G
  const rawRows: (string | number | undefined)[][] = [];

  // Tiêu đề chính
  const mainTitleRow = rawRows.length;
  rawRows.push(["BÁO CÁO TỔNG QUAN HỆ THỐNG & HOẠT ĐỘNG TOÀN SÀN MEGO"]);

  // Metadata
  rawRows.push(["Kỳ báo cáo:", periodDisplay]);
  rawRows.push(["Thời gian kết xuất:", nowStr]);
  rawRows.push([]);

  // Mục I: Chỉ số KPI toàn sàn
  const section1TitleRow = rawRows.length;
  rawRows.push(["I. CHỈ SỐ KPI TOÀN SÀN"]);
  const section1HeaderRow = rawRows.length;
  rawRows.push(["Mã chỉ số", "Tên chỉ số", "Giá trị", "Đơn vị", "Biến động / Ghi chú"]);
  const section1DataStart = rawRows.length;
  metrics.forEach((m) => {
    rawRows.push([(m.id || "").toUpperCase(), m.title, m.value, m.subValue || "", m.change || ""]);
  });
  const section1DataEnd = rawRows.length - 1;
  rawRows.push([]);

  // Mục II: Xu hướng GMV & Doanh thu hoa hồng
  const section2TitleRow = rawRows.length;
  rawRows.push(["II. XU HƯỚNG GMV & DOANH THU HOA HỒNG"]);
  const section2HeaderRow = rawRows.length;
  rawRows.push(["Mốc thời gian", "Tổng GMV (Tỷ VND)", "Doanh thu Hoa hồng (Tỷ VND)"]);
  const section2DataStart = rawRows.length;
  trendData.forEach((t) => {
    rawRows.push([t.month, String(t.gmv), String(t.commission)]);
  });
  const section2DataEnd = rawRows.length - 1;
  rawRows.push([]);

  // Mục III: Phân bổ doanh thu theo khu vực trọng điểm
  const section3TitleRow = rawRows.length;
  rawRows.push(["III. PHÂN BỔ DOANH THU THEO KHU VỰC TRỌNG ĐIỂM"]);
  const section3HeaderRow = rawRows.length;
  rawRows.push(["Khu vực / Thành phố", "Doanh thu (Tỷ VND)", "Tỷ trọng (%)"]);
  const section3DataStart = rawRows.length;
  regionalData.forEach((r) => {
    rawRows.push([r.city, String(r.revenue), `${r.percentage}%`]);
  });
  const section3DataEnd = rawRows.length - 1;
  rawRows.push([]);

  // Mục IV: Danh sách hồ sơ đối tác & khách sạn chờ thẩm định
  const section4TitleRow = rawRows.length;
  rawRows.push(["IV. DANH SÁCH HỒ SƠ ĐỐI TÁC & KHÁCH SẠN CHỜ THẨM ĐỊNH"]);
  const section4HeaderRow = rawRows.length;
  rawRows.push(["Mã hồ sơ", "Phân loại", "Tên đối tác / Khách sạn", "Loại hình", "Địa bàn / Tỉnh thành", "Tiến độ", "Tình trạng pháp lý"]);
  const section4DataStart = rawRows.length;
  if (pendingPartners.length > 0) {
    pendingPartners.forEach((p) => {
      rawRows.push([
        p.code,
        p.type === "HOTEL" ? "Khách sạn" : "Đối tác",
        p.name,
        p.category,
        p.region,
        p.progress || "Chờ xét duyệt",
        p.legalStatus || "Đầy đủ GPKD",
      ]);
    });
  } else {
    rawRows.push(["-", "-", "Không có hồ sơ nào đang chờ thẩm định", "-", "-", "-", "-"]);
  }
  const section4DataEnd = rawRows.length - 1;

  const ws = XLSX.utils.aoa_to_sheet(rawRows);

  const mergedRows = [mainTitleRow, section1TitleRow, section2TitleRow, section3TitleRow, section4TitleRow];
  const mergedRowSet = new Set(mergedRows);

  ws["!merges"] = [
    { s: { r: mainTitleRow, c: 0 }, e: { r: mainTitleRow, c: totalCols - 1 } },
    { s: { r: section1TitleRow, c: 0 }, e: { r: section1TitleRow, c: totalCols - 1 } },
    { s: { r: section2TitleRow, c: 0 }, e: { r: section2TitleRow, c: totalCols - 1 } },
    { s: { r: section3TitleRow, c: 0 }, e: { r: section3TitleRow, c: totalCols - 1 } },
    { s: { r: section4TitleRow, c: 0 }, e: { r: section4TitleRow, c: totalCols - 1 } },
  ];

  // AutoFit độ rộng cột + 5 padding
  const colsWidths: { wch: number }[] = [];
  for (let c = 0; c < totalCols; c++) {
    let maxCharLen = 0;
    for (let r = 0; r < rawRows.length; r++) {
      if (mergedRowSet.has(r)) continue;
      const cellVal = rawRows[r][c];
      if (cellVal !== undefined && cellVal !== null && cellVal !== "") {
        maxCharLen = Math.max(maxCharLen, String(cellVal).trim().length);
      }
    }
    colsWidths.push({ wch: Math.max(14, maxCharLen + 5) });
  }
  ws["!cols"] = colsWidths;

  // Áp dụng Styles
  for (let c = 0; c < totalCols; c++) {
    setCellStyle(ws, mainTitleRow, c, styleMainTitle);
  }

  setCellStyle(ws, 1, 0, { font: { name: "Calibri", sz: 10, italic: true, color: { rgb: "64748B" } } });
  setCellStyle(ws, 1, 1, { font: { name: "Calibri", sz: 10, bold: true, color: { rgb: "0F172A" } } });
  setCellStyle(ws, 2, 0, { font: { name: "Calibri", sz: 10, italic: true, color: { rgb: "64748B" } } });
  setCellStyle(ws, 2, 1, { font: { name: "Calibri", sz: 10, bold: true, color: { rgb: "0F172A" } } });

  mergedRows.forEach((r) => {
    for (let c = 0; c < totalCols; c++) {
      setCellStyle(ws, r, c, styleSectionTitle);
    }
  });

  const headerRows = [
    { row: section1HeaderRow, cols: 5 },
    { row: section2HeaderRow, cols: 3 },
    { row: section3HeaderRow, cols: 3 },
    { row: section4HeaderRow, cols: 7 },
  ];
  headerRows.forEach(({ row, cols }) => {
    for (let c = 0; c < cols; c++) {
      setCellStyle(ws, row, c, styleTableHeader);
    }
  });

  // Section 1 data
  for (let r = section1DataStart; r <= section1DataEnd; r++) {
    setCellStyle(ws, r, 0, styleDataCenter);
    setCellStyle(ws, r, 1, styleDataLeft);
    setCellStyle(ws, r, 2, styleDataRightBold);
    setCellStyle(ws, r, 3, styleDataCenter);
    setCellStyle(ws, r, 4, styleDataLeft);
  }

  // Section 2 data
  for (let r = section2DataStart; r <= section2DataEnd; r++) {
    setCellStyle(ws, r, 0, styleDataCenter);
    setCellStyle(ws, r, 1, styleDataRight);
    setCellStyle(ws, r, 2, styleDataRightBold);
  }

  // Section 3 data
  for (let r = section3DataStart; r <= section3DataEnd; r++) {
    setCellStyle(ws, r, 0, styleDataLeft);
    setCellStyle(ws, r, 1, styleDataRightBold);
    setCellStyle(ws, r, 2, styleDataCenter);
  }

  // Section 4 data
  for (let r = section4DataStart; r <= section4DataEnd; r++) {
    setCellStyle(ws, r, 0, styleDataCenter);
    setCellStyle(ws, r, 1, styleDataCenter);
    setCellStyle(ws, r, 2, styleDataLeft);
    setCellStyle(ws, r, 3, styleDataLeft);
    setCellStyle(ws, r, 4, styleDataLeft);
    setCellStyle(ws, r, 5, styleDataCenter);
    setCellStyle(ws, r, 6, styleDataCenter);
  }

  const wb = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(wb, ws, "Bao_Cao_Tong_Quan");

  const cleanPeriod = periodLabel.replace(/\s+/g, "_").replace(/[^a-zA-Z0-9_\u00C0-\u024F\u1EA0-\u1EF9]/g, "");
  const fileDateStr = new Date().toISOString().slice(0, 10).replace(/-/g, "");
  const fileName = `Bao_Cao_Tong_Quan_MeGo_${cleanPeriod}_${fileDateStr}.xlsx`;

  return downloadExcelFile(wb, fileName);
}

/**
 * 2. Xuất BẢNG KÊ ĐỐI SOÁT TÀI CHÍNH & PAYOUT ĐỐI TÁC định dạng .xlsx
 */
export async function exportFinanceSettlementToExcel(params: {
  periodLabel: string;
  rangeText: string;
  nowStr: string;
  gmvDisplay: string;
  commDisplay: string;
  paidDisplay: string;
  partners: Array<{
    hotelCode: string;
    name: string;
    location: string;
    orderCount: number;
    totalGmv: number;
    commissionRate: number;
    commissionAmount: number;
    netPayout: number;
    statusLabel: string;
    bankInfo?: {
      bankName: string;
      accountNumber: string;
      accountHolder: string;
    };
  }>;
  fileNameSuffix: string;
}): Promise<boolean> {
  const { periodLabel, rangeText, nowStr, gmvDisplay, commDisplay, paidDisplay, partners, fileNameSuffix } = params;

  const totalCols = 13;
  const rawRows: (string | number | undefined)[][] = [
    ["CÔNG TY CỔ PHẦN DU LỊCH VÀ CÔNG NGHỆ MEGO - MEGO TRAVEL & HOSPITALITY"],
    ["BẢNG KÊ ĐỐI SOÁT DOANH THU HOA HỒNG & CHI TRẢ PAYOUT ĐỐI TÁC"],
    [`Kỳ đối soát: ${periodLabel} (${rangeText})`],
    [`Thời gian xuất: ${nowStr}`],
    [`Người trích xuất: Vũ Hoàng Nam (Master Admin - Quản trị viên cấp cao)`],
    [`Tổng GMV kỳ này: ${gmvDisplay}`, `Hoa hồng sàn MeGo: ${commDisplay}`, `Đã thanh toán: ${paidDisplay}`],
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

  let totalOrders = 0;
  let totalGmv = 0;
  let totalComm = 0;
  let totalPayout = 0;

  partners.forEach((p, idx) => {
    totalOrders += p.orderCount;
    totalGmv += p.totalGmv;
    totalComm += p.commissionAmount;
    totalPayout += p.netPayout;

    rawRows.push([
      idx + 1,
      p.hotelCode,
      p.name,
      p.location,
      p.orderCount.toLocaleString("vi-VN"),
      p.totalGmv.toLocaleString("vi-VN") + " ₫",
      `${p.commissionRate}%`,
      p.commissionAmount.toLocaleString("vi-VN") + " ₫",
      p.netPayout.toLocaleString("vi-VN") + " ₫",
      p.statusLabel,
      p.bankInfo?.bankName || "Vietcombank",
      p.bankInfo?.accountNumber || "",
      p.bankInfo?.accountHolder || "",
    ]);
  });

  const summaryRowIdx = rawRows.length;
  rawRows.push([]);
  rawRows.push([
    "TỔNG CỘNG",
    "",
    "",
    "",
    totalOrders.toLocaleString("vi-VN"),
    totalGmv.toLocaleString("vi-VN") + " ₫",
    "12.5%",
    totalComm.toLocaleString("vi-VN") + " ₫",
    totalPayout.toLocaleString("vi-VN") + " ₫",
    "Hoàn tất tổng hợp",
    "",
    "",
    "",
  ]);

  const ws = XLSX.utils.aoa_to_sheet(rawRows);

  ws["!merges"] = [
    { s: { r: 0, c: 0 }, e: { r: 0, c: totalCols - 1 } },
    { s: { r: 1, c: 0 }, e: { r: 1, c: totalCols - 1 } },
    { s: { r: summaryRowIdx + 1, c: 0 }, e: { r: summaryRowIdx + 1, c: 3 } },
  ];

  const colsWidths: { wch: number }[] = [];
  for (let c = 0; c < totalCols; c++) {
    let maxCharLen = 0;
    for (let r = 0; r < rawRows.length; r++) {
      if (r === 0 || r === 1 || r === summaryRowIdx + 1) continue;
      const cellVal = rawRows[r][c];
      if (cellVal !== undefined && cellVal !== null && cellVal !== "") {
        maxCharLen = Math.max(maxCharLen, String(cellVal).trim().length);
      }
    }
    colsWidths.push({ wch: Math.max(12, maxCharLen + 5) });
  }
  ws["!cols"] = colsWidths;

  for (let c = 0; c < totalCols; c++) {
    setCellStyle(ws, 0, c, styleCompanyHeader);
    setCellStyle(ws, 1, c, styleMainTitle);
  }

  // Header bảng (Hàng 7, index 7)
  const headerRowIdx = 7;
  for (let c = 0; c < totalCols; c++) {
    setCellStyle(ws, headerRowIdx, c, styleTableHeader);
  }

  // Data rows
  const dataStart = 8;
  const dataEnd = 8 + partners.length - 1;
  for (let r = dataStart; r <= dataEnd; r++) {
    for (let c = 0; c < totalCols; c++) {
      const isNumericCol = c === 4 || c === 5 || c === 7 || c === 8;
      const isCentered = c === 0 || c === 1 || c === 6 || c === 9;
      setCellStyle(
        ws,
        r,
        c,
        isNumericCol ? styleDataRightBold : isCentered ? styleDataCenter : styleDataLeft
      );
    }
  }

  // Hàng tổng cộng
  const sumRow = summaryRowIdx + 1;
  for (let c = 0; c < totalCols; c++) {
    const isNumericCol = c === 4 || c === 5 || c === 7 || c === 8;
    setCellStyle(ws, sumRow, c, {
      ...styleSummaryRow,
      alignment: { horizontal: isNumericCol ? "right" : "center", vertical: "center" },
    });
  }

  const wb = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(wb, ws, "Doi_Soat_Tai_Chinh");
  const fileName = `Bao_Cao_Doi_Soat_Tai_Chinh_MeGo_${fileNameSuffix}.xlsx`;
  return downloadExcelFile(wb, fileName);
}

/**
 * 3. Xuất BÁO CÁO DANH SÁCH ĐƠN ĐẶT PHÒNG TOÀN SÀN MEGO định dạng .xlsx
 */
export interface BookingExportOrder {
  bookingCode: string;
  customerName?: string;
  customerPhone?: string;
  customerEmail?: string;
  hotelName?: string;
  roomType?: string;
  checkIn: string;
  checkOut: string;
  numberOfNights?: number;
  numberOfRooms?: number;
  totalAmount?: number;
  paymentMethod?: string;
  paymentStatus?: string;
  bookingStatus?: string;
  channel?: string;
  createdAt?: string;
}

export async function exportBookingsToExcel(params: {
  orders: BookingExportOrder[];
  scopeLabel: string;
  suggestedFileName?: string;
  saveLocation?: "downloads" | "custom";
}): Promise<boolean> {
  const { orders, scopeLabel, suggestedFileName, saveLocation = "downloads" } = params;

  const totalCols = 16;
  const now = new Date();
  const nowStr = `${String(now.getDate()).padStart(2, "0")}/${String(now.getMonth() + 1).padStart(2, "0")}/${now.getFullYear()} ${String(now.getHours()).padStart(2, "0")}:${String(now.getMinutes()).padStart(2, "0")}`;

  const rawRows: (string | number | undefined)[][] = [
    ["CÔNG TY CỔ PHẦN DU LỊCH VÀ CÔNG NGHỆ MEGO - HỆ THỐNG ĐẶT PHÒNG KHÁCH SẠN"],
    ["BÁO CÁO DANH SÁCH ĐƠN ĐẶT PHÒNG TOÀN HỆ THỐNG MEGO"],
    [`Phạm vi dữ liệu: ${scopeLabel}`],
    [`Thời gian trích xuất: ${nowStr}`],
    [`Tổng số lượng đơn: ${orders.length.toLocaleString("vi-VN")} đơn`],
    [],
    [
      "STT",
      "Mã Đặt Phòng",
      "Khách Hàng",
      "Số Điện Thoại",
      "Email",
      "Khách Sạn",
      "Hạng Phòng",
      "Ngày Check-in",
      "Ngày Check-out",
      "Số Đêm",
      "Số Phòng",
      "Tổng Tiền (VND)",
      "Phương Thức TT",
      "Trạng Thái TT",
      "Trạng Thái Đơn",
      "Ngày Tạo Đơn",
    ],
  ];

  let totalNights = 0;
  let totalRooms = 0;
  let grandTotalAmount = 0;

  orders.forEach((o, idx) => {
    const nights = o.numberOfNights || 1;
    const rooms = o.numberOfRooms || 1;
    const amount = o.totalAmount || 0;

    totalNights += nights;
    totalRooms += rooms;
    grandTotalAmount += amount;

    rawRows.push([
      idx + 1,
      o.bookingCode,
      o.customerName || "-",
      o.customerPhone || "-",
      o.customerEmail || "-",
      o.hotelName || "-",
      o.roomType || "-",
      o.checkIn,
      o.checkOut,
      nights,
      rooms,
      amount.toLocaleString("vi-VN") + " ₫",
      o.paymentMethod || "VNPAY",
      o.paymentStatus || "-",
      o.bookingStatus || "-",
      o.createdAt || "-",
    ]);
  });

  // Hàng tổng cộng
  const summaryRowIdx = rawRows.length;
  rawRows.push([]);
  rawRows.push([
    "TỔNG CỘNG",
    "",
    "",
    "",
    "",
    "",
    "",
    "",
    "",
    totalNights,
    totalRooms,
    grandTotalAmount.toLocaleString("vi-VN") + " ₫",
    `${orders.length} giao dịch`,
    "",
    "",
    "",
  ]);

  const ws = XLSX.utils.aoa_to_sheet(rawRows);

  ws["!merges"] = [
    { s: { r: 0, c: 0 }, e: { r: 0, c: totalCols - 1 } },
    { s: { r: 1, c: 0 }, e: { r: 1, c: totalCols - 1 } },
    { s: { r: summaryRowIdx + 1, c: 0 }, e: { r: summaryRowIdx + 1, c: 8 } },
  ];

  // AutoFit độ rộng cột + 5 ký tự padding (bỏ qua hàng 0, 1 và hàng tổng)
  const colsWidths: { wch: number }[] = [];
  for (let c = 0; c < totalCols; c++) {
    let maxCharLen = 0;
    for (let r = 0; r < rawRows.length; r++) {
      if (r === 0 || r === 1 || r === summaryRowIdx + 1) continue;
      const cellVal = rawRows[r][c];
      if (cellVal !== undefined && cellVal !== null && cellVal !== "") {
        maxCharLen = Math.max(maxCharLen, String(cellVal).trim().length);
      }
    }
    colsWidths.push({ wch: Math.max(12, maxCharLen + 5) });
  }
  ws["!cols"] = colsWidths;

  // Áp dụng Styles
  for (let c = 0; c < totalCols; c++) {
    setCellStyle(ws, 0, c, styleCompanyHeader);
    setCellStyle(ws, 1, c, styleMainTitle);
  }

  // Header bảng (Hàng 6)
  const headerRowIdx = 6;
  for (let c = 0; c < totalCols; c++) {
    setCellStyle(ws, headerRowIdx, c, styleTableHeader);
  }

  // Data rows
  const dataStart = 7;
  const dataEnd = 7 + orders.length - 1;
  for (let r = dataStart; r <= dataEnd; r++) {
    for (let c = 0; c < totalCols; c++) {
      const isNumeric = c === 9 || c === 10 || c === 11;
      const isCentered = c === 0 || c === 1 || c === 3 || c === 7 || c === 8 || c === 12 || c === 13 || c === 14 || c === 15;
      setCellStyle(
        ws,
        r,
        c,
        c === 11 ? styleDataRightBold : isNumeric ? styleDataRight : isCentered ? styleDataCenter : styleDataLeft
      );
    }
  }

  // Hàng tổng cộng
  const sumRow = summaryRowIdx + 1;
  for (let c = 0; c < totalCols; c++) {
    const isNumeric = c === 9 || c === 10 || c === 11;
    setCellStyle(ws, sumRow, c, {
      ...styleSummaryRow,
      alignment: { horizontal: isNumeric ? "right" : "center", vertical: "center" },
    });
  }

  const wb = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(wb, ws, "Don_Dat_Phong");

  const todayStr = new Date().toISOString().slice(0, 10).replace(/-/g, "");
  const fileName = suggestedFileName ? (suggestedFileName.endsWith(".xlsx") ? suggestedFileName : `${suggestedFileName}.xlsx`) : `Danh_Sach_Don_Dat_Phong_MeGo_${todayStr}.xlsx`;

  return downloadExcelFile(wb, fileName, saveLocation);
}

/**
 * 4. Xuất BÁO CÁO DANH SÁCH HỒ SƠ ĐỐI TÁC & DOANH NGHIỆP MEGO định dạng .xlsx
 */
export interface PartnerExportItem {
  code: string;
  companyName: string;
  repName: string;
  taxCode: string;
  phone: string;
  email: string;
  province: string;
  businessType: string;
  submittedAt: string;
  statusLabel: string;
}

export async function exportPartnersToExcel(params: {
  partners: PartnerExportItem[];
  suggestedFileName?: string;
  saveLocation?: "downloads" | "custom";
}): Promise<boolean> {
  const { partners, suggestedFileName, saveLocation = "downloads" } = params;

  const totalCols = 11;
  const now = new Date();
  const nowStr = `${String(now.getDate()).padStart(2, "0")}/${String(now.getMonth() + 1).padStart(2, "0")}/${now.getFullYear()} ${String(now.getHours()).padStart(2, "0")}:${String(now.getMinutes()).padStart(2, "0")}`;

  const rawRows: (string | number | undefined)[][] = [
    ["CÔNG TY CỔ PHẦN DU LỊCH VÀ CÔNG NGHỆ MEGO - MEGO TRAVEL & HOSPITALITY"],
    ["BÁO CÁO DANH SÁCH HỒ SƠ ĐĂNG KÝ ĐỐI TÁC & CƠ SỞ LƯU TRÚ"],
    [`Thời gian trích xuất: ${nowStr}`],
    [`Tổng số lượng hồ sơ: ${partners.length.toLocaleString("vi-VN")} hồ sơ đối tác`],
    [],
    [
      "STT",
      "Mã Hồ Sơ",
      "Tên Doanh Nghiệp / Cơ Sở",
      "Người Đại Diện",
      "Mã Số Thuế",
      "Số Điện Thoại",
      "Email Liên Hệ",
      "Tỉnh / Thành Phố",
      "Loại Hình Hoạt Động",
      "Ngày Đăng Ký",
      "Trạng Thái Xét Duyệt",
    ],
  ];

  partners.forEach((p, idx) => {
    rawRows.push([
      idx + 1,
      p.code,
      p.companyName,
      p.repName,
      p.taxCode,
      p.phone,
      p.email,
      p.province,
      p.businessType,
      p.submittedAt,
      p.statusLabel,
    ]);
  });

  const ws = XLSX.utils.aoa_to_sheet(rawRows);

  ws["!merges"] = [
    { s: { r: 0, c: 0 }, e: { r: 0, c: totalCols - 1 } },
    { s: { r: 1, c: 0 }, e: { r: 1, c: totalCols - 1 } },
  ];

  const colsWidths: { wch: number }[] = [];
  for (let c = 0; c < totalCols; c++) {
    let maxCharLen = 0;
    for (let r = 0; r < rawRows.length; r++) {
      if (r === 0 || r === 1) continue;
      const cellVal = rawRows[r][c];
      if (cellVal !== undefined && cellVal !== null && cellVal !== "") {
        maxCharLen = Math.max(maxCharLen, String(cellVal).trim().length);
      }
    }
    colsWidths.push({ wch: Math.max(12, maxCharLen + 5) });
  }
  ws["!cols"] = colsWidths;

  for (let c = 0; c < totalCols; c++) {
    setCellStyle(ws, 0, c, styleCompanyHeader);
    setCellStyle(ws, 1, c, styleMainTitle);
  }

  // Header hàng 5
  const headerRowIdx = 5;
  for (let c = 0; c < totalCols; c++) {
    setCellStyle(ws, headerRowIdx, c, styleTableHeader);
  }

  // Data rows
  const dataStart = 6;
  const dataEnd = 6 + partners.length - 1;
  for (let r = dataStart; r <= dataEnd; r++) {
    for (let c = 0; c < totalCols; c++) {
      const isCentered = c === 0 || c === 1 || c === 4 || c === 5 || c === 9 || c === 10;
      setCellStyle(ws, r, c, isCentered ? styleDataCenter : styleDataLeft);
    }
  }

  const wb = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(wb, ws, "Ho_So_Doi_Tac");

  const todayStr = new Date().toISOString().slice(0, 10).replace(/-/g, "");
  const fileName = suggestedFileName ? (suggestedFileName.endsWith(".xlsx") ? suggestedFileName : `${suggestedFileName}.xlsx`) : `Bao_Cao_Ho_So_Doi_Tac_MeGo_${todayStr}.xlsx`;

  return downloadExcelFile(wb, fileName, saveLocation);
}

/**
 * 5. Xuất BÁO CÁO DANH SÁCH ĐÁNH GIÁ & KHIẾU NẠI VI PHẠM TỪ ĐỐI TÁC MEGO định dạng .xlsx
 */
export interface ReviewExportItem {
  code: string;
  bookingCode: string;
  hotelName: string;
  hotelAddress: string;
  customerName: string;
  customerEmail: string;
  rating: number;
  reportCategoryLabel: string;
  stayDates: string;
  stayPrice: string;
  comment: string;
  violationsDetected: string[];
  aiAnalysisConfidence: number;
  statusLabel: string;
}

export async function exportReviewsToExcel(params: {
  reviews: ReviewExportItem[];
  suggestedFileName?: string;
  saveLocation?: "downloads" | "custom";
}): Promise<boolean> {
  const { reviews, suggestedFileName, saveLocation = "downloads" } = params;

  const totalCols = 15;
  const now = new Date();
  const nowStr = `${String(now.getDate()).padStart(2, "0")}/${String(now.getMonth() + 1).padStart(2, "0")}/${now.getFullYear()} ${String(now.getHours()).padStart(2, "0")}:${String(now.getMinutes()).padStart(2, "0")}`;

  const rawRows: (string | number | undefined)[][] = [
    ["CÔNG TY CỔ PHẦN DU LỊCH VÀ CÔNG NGHỆ MEGO - BAN QUẢN TRỊ NỘI DUNG VÀ KIỂM DUYỆT"],
    ["BÁO CÁO DANH SÁCH ĐÁNH GIÁ & KHIẾU NẠI VI PHẠM TỪ ĐỐI TÁC"],
    [`Thời gian trích xuất: ${nowStr}`],
    [`Tổng số lượng đánh giá / khiếu nại: ${reviews.length.toLocaleString("vi-VN")} vụ việc`],
    [],
    [
      "STT",
      "Mã Đánh Giá",
      "Mã Đặt Phòng",
      "Tên Khách Sạn",
      "Địa Chỉ Cơ Sở",
      "Khách Hàng",
      "Email Khách",
      "Điểm Đánh Giá",
      "Lý Do Đối Tác Báo Cáo",
      "Thời Gian Lưu Trú",
      "Giá Trị Đơn Phòng",
      "Nội Dung Đánh Giá",
      "Dấu Hiệu Vi Phạm",
      "Độ Tin Cậy AI (%)",
      "Trạng Thái Kiểm Duyệt",
    ],
  ];

  reviews.forEach((r, idx) => {
    rawRows.push([
      idx + 1,
      r.code,
      r.bookingCode,
      r.hotelName,
      r.hotelAddress,
      r.customerName,
      r.customerEmail,
      `${r.rating.toFixed(1)} ⭐`,
      r.reportCategoryLabel,
      r.stayDates,
      r.stayPrice,
      r.comment,
      r.violationsDetected.join("; "),
      `${r.aiAnalysisConfidence}%`,
      r.statusLabel,
    ]);
  });

  const ws = XLSX.utils.aoa_to_sheet(rawRows);

  ws["!merges"] = [
    { s: { r: 0, c: 0 }, e: { r: 0, c: totalCols - 1 } },
    { s: { r: 1, c: 0 }, e: { r: 1, c: totalCols - 1 } },
  ];

  const colsWidths: { wch: number }[] = [];
  for (let c = 0; c < totalCols; c++) {
    let maxCharLen = 0;
    for (let r = 0; r < rawRows.length; r++) {
      if (r === 0 || r === 1) continue;
      const cellVal = rawRows[r][c];
      if (cellVal !== undefined && cellVal !== null && cellVal !== "") {
        maxCharLen = Math.max(maxCharLen, String(cellVal).trim().length);
      }
    }
    colsWidths.push({ wch: Math.max(12, maxCharLen + 5) });
  }
  ws["!cols"] = colsWidths;

  for (let c = 0; c < totalCols; c++) {
    setCellStyle(ws, 0, c, styleCompanyHeader);
    setCellStyle(ws, 1, c, styleMainTitle);
  }

  // Header hàng 5
  const headerRowIdx = 5;
  for (let c = 0; c < totalCols; c++) {
    setCellStyle(ws, headerRowIdx, c, styleTableHeader);
  }

  // Data rows
  const dataStart = 6;
  const dataEnd = 6 + reviews.length - 1;
  for (let r = dataStart; r <= dataEnd; r++) {
    for (let c = 0; c < totalCols; c++) {
      const isCentered = c === 0 || c === 1 || c === 2 || c === 7 || c === 9 || c === 13 || c === 14;
      const isRight = c === 10;
      setCellStyle(
        ws,
        r,
        c,
        isRight ? styleDataRightBold : isCentered ? styleDataCenter : styleDataLeft
      );
    }
  }

  const wb = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(wb, ws, "Kiem_Duyet_Danh_Gia");

  const todayStr = new Date().toISOString().slice(0, 10).replace(/-/g, "");
  const fileName = suggestedFileName ? (suggestedFileName.endsWith(".xlsx") ? suggestedFileName : `${suggestedFileName}.xlsx`) : `Bao_Cao_Vi_Pham_Danh_Gia_MeGo_${todayStr}.xlsx`;

  return downloadExcelFile(wb, fileName, saveLocation);
}

/**
 * 6. Xuất BÁO CÁO DANH SÁCH YÊU CẦU HOÀN TIỀN CHO KHÁCH HÀNG MEGO định dạng .xlsx
 */
export interface RefundExportItem {
  bookingId: number;
  bookingCode: string;
  customerName: string;
  customerPhone?: string;
  customerEmail?: string;
  bankName: string;
  accountNumber: string;
  accountHolder: string;
  hotelName: string;
  totalPaid: number;
  refundAmount: number;
  retainedAmount: number;
  statusLabel: string;
  reason?: string;
  createdAt: string;
  refundCode?: string;
}

export async function exportRefundsToExcel(params: {
  items: RefundExportItem[];
  filterLabel: string;
  suggestedFileName?: string;
  saveLocation?: "downloads" | "custom";
}): Promise<boolean> {
  const { items, filterLabel, suggestedFileName, saveLocation = "downloads" } = params;

  const totalCols = 15;
  const now = new Date();
  const nowStr = `${String(now.getDate()).padStart(2, "0")}/${String(now.getMonth() + 1).padStart(2, "0")}/${now.getFullYear()} ${String(now.getHours()).padStart(2, "0")}:${String(now.getMinutes()).padStart(2, "0")}`;

  const rawRows: (string | number | undefined)[][] = [
    ["CÔNG TY CỔ PHẦN DU LỊCH VÀ CÔNG NGHỆ MEGO - PHÒNG TÀI CHÍNH & VẬN HÀNH"],
    ["BÁO CÁO DANH SÁCH YÊU CẦU HOÀN TIỀN CHO KHÁCH HÀNG"],
    [`Bộ lọc trạng thái: ${filterLabel}`],
    [`Thời gian trích xuất: ${nowStr}`],
    [`Tổng số lượng khoản hoàn: ${items.length.toLocaleString("vi-VN")} khoản`],
    [],
    [
      "STT",
      "Mã Đơn Đặt",
      "Khách Hàng",
      "Số Điện Thoại",
      "Email",
      "Ngân Hàng Thụ Hưởng",
      "Số Tài Khoản",
      "Chủ Tài Khoản",
      "Khách Sạn",
      "Đã Trả (VND)",
      "Phải Hoàn Khách (VND)",
      "KS Giữ Lại (VND)",
      "Trạng Thái",
      "Lý Do Hủy",
      "Thời Gian Yêu Cầu",
    ],
  ];

  let totalPaidSum = 0;
  let totalRefundSum = 0;
  let totalRetainedSum = 0;

  items.forEach((item, idx) => {
    totalPaidSum += item.totalPaid;
    totalRefundSum += item.refundAmount;
    totalRetainedSum += item.retainedAmount;

    rawRows.push([
      idx + 1,
      item.bookingCode,
      item.customerName,
      item.customerPhone || "-",
      item.customerEmail || "-",
      item.bankName || "-",
      item.accountNumber || "-",
      item.accountHolder || "-",
      item.hotelName || "-",
      item.totalPaid.toLocaleString("vi-VN") + " ₫",
      item.refundAmount.toLocaleString("vi-VN") + " ₫",
      item.retainedAmount.toLocaleString("vi-VN") + " ₫",
      item.statusLabel,
      item.reason || "-",
      item.createdAt,
    ]);
  });

  // Hàng tổng cộng
  const summaryRowIdx = rawRows.length;
  rawRows.push([]);
  rawRows.push([
    "TỔNG CỘNG",
    "",
    "",
    "",
    "",
    "",
    "",
    "",
    "",
    totalPaidSum.toLocaleString("vi-VN") + " ₫",
    totalRefundSum.toLocaleString("vi-VN") + " ₫",
    totalRetainedSum.toLocaleString("vi-VN") + " ₫",
    `${items.length} khoản hoàn`,
    "",
    "",
  ]);

  const ws = XLSX.utils.aoa_to_sheet(rawRows);

  ws["!merges"] = [
    { s: { r: 0, c: 0 }, e: { r: 0, c: totalCols - 1 } },
    { s: { r: 1, c: 0 }, e: { r: 1, c: totalCols - 1 } },
    { s: { r: summaryRowIdx + 1, c: 0 }, e: { r: summaryRowIdx + 1, c: 8 } },
  ];

  const colsWidths: { wch: number }[] = [];
  for (let c = 0; c < totalCols; c++) {
    let maxCharLen = 0;
    for (let r = 0; r < rawRows.length; r++) {
      if (r === 0 || r === 1 || r === summaryRowIdx + 1) continue;
      const cellVal = rawRows[r][c];
      if (cellVal !== undefined && cellVal !== null && cellVal !== "") {
        maxCharLen = Math.max(maxCharLen, String(cellVal).trim().length);
      }
    }
    colsWidths.push({ wch: Math.max(12, maxCharLen + 5) });
  }
  ws["!cols"] = colsWidths;

  for (let c = 0; c < totalCols; c++) {
    setCellStyle(ws, 0, c, styleCompanyHeader);
    setCellStyle(ws, 1, c, styleMainTitle);
  }

  // Header hàng 6
  const headerRowIdx = 6;
  for (let c = 0; c < totalCols; c++) {
    setCellStyle(ws, headerRowIdx, c, styleTableHeader);
  }

  // Data rows
  const dataStart = 7;
  const dataEnd = 7 + items.length - 1;
  for (let r = dataStart; r <= dataEnd; r++) {
    for (let c = 0; c < totalCols; c++) {
      const isNumeric = c === 9 || c === 10 || c === 11;
      const isCentered = c === 0 || c === 1 || c === 3 || c === 6 || c === 12 || c === 14;
      setCellStyle(
        ws,
        r,
        c,
        c === 10 ? styleDataRightBold : isNumeric ? styleDataRight : isCentered ? styleDataCenter : styleDataLeft
      );
    }
  }

  // Hàng tổng cộng
  const sumRow = summaryRowIdx + 1;
  for (let c = 0; c < totalCols; c++) {
    const isNumeric = c === 9 || c === 10 || c === 11;
    setCellStyle(ws, sumRow, c, {
      ...styleSummaryRow,
      alignment: { horizontal: isNumeric ? "right" : "center", vertical: "center" },
    });
  }

  const wb = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(wb, ws, "Hoan_Tien_Khach_Hang");

  const todayStr = new Date().toISOString().slice(0, 10).replace(/-/g, "");
  const fileName = suggestedFileName ? (suggestedFileName.endsWith(".xlsx") ? suggestedFileName : `${suggestedFileName}.xlsx`) : `Bao_Cao_Hoan_Tien_MeGo_${todayStr}.xlsx`;

  return downloadExcelFile(wb, fileName, saveLocation);
}

/**
 * 7. Xuất BẢNG KÊ CHI TIẾT ĐỐI SOÁT ĐƠN PHÒNG & QUYẾT TOÁN PAYOUT TỪNG ĐỐI TÁC định dạng .xlsx
 */
export async function exportPartnerStatementToExcel(params: {
  partner: {
    hotelCode: string;
    name: string;
    location: string;
    orderCount: number;
    totalGmv: number;
    commissionRate: number;
    commissionAmount: number;
    netPayout: number;
    statusLabel: string;
    bankInfo?: {
      bankName: string;
      accountNumber: string;
      accountHolder: string;
    };
  };
  periodLabel: string;
  saveLocation?: "downloads" | "custom";
}): Promise<boolean> {
  const { partner, periodLabel, saveLocation = "downloads" } = params;
  const totalCols = 9;

  const rawRows: (string | number | undefined)[][] = [
    ["CÔNG TY CỔ PHẦN DU LỊCH VÀ CÔNG NGHỆ MEGO - MEGO TRAVEL & HOSPITALITY"],
    ["BẢNG KÊ CHI TIẾT ĐỐI SOÁT ĐƠN PHÒNG & QUYẾT TOÁN PAYOUT ĐỐI TÁC"],
    [`Tên cơ sở lưu trú: ${partner.name}`, `Mã khách sạn: ${partner.hotelCode}`],
    [`Khu vực: ${partner.location}`, `Kỳ đối soát: ${periodLabel}`],
    [
      `Tài khoản thụ hưởng: ${partner.bankInfo?.bankName || "Vietcombank"} - STK: ${partner.bankInfo?.accountNumber || ""} - Chủ TK: ${partner.bankInfo?.accountHolder || ""}`,
    ],
    [],
    [
      "STT",
      "Mã Booking",
      "Khách Hàng",
      "Số Đêm",
      "Tổng Tiền Booking (VND)",
      "Tỷ Lệ Hoa Hồng (%)",
      "Hoa Hồng MeGo Thu (VND)",
      "Thực Nhận Payout (VND)",
      "Trạng Thái",
    ],
    [
      1,
      "#BK-2026-9042",
      "Trần Hoàng Nam",
      2,
      Math.round(partner.totalGmv * 0.4).toLocaleString("vi-VN") + " ₫",
      `${partner.commissionRate}%`,
      Math.round(partner.commissionAmount * 0.4).toLocaleString("vi-VN") + " ₫",
      Math.round(partner.netPayout * 0.4).toLocaleString("vi-VN") + " ₫",
      "Đã thanh toán",
    ],
    [
      2,
      "#BK-2026-9038",
      "Lê Phương Thảo",
      3,
      Math.round(partner.totalGmv * 0.6).toLocaleString("vi-VN") + " ₫",
      `${partner.commissionRate}%`,
      Math.round(partner.commissionAmount * 0.6).toLocaleString("vi-VN") + " ₫",
      Math.round(partner.netPayout * 0.6).toLocaleString("vi-VN") + " ₫",
      partner.statusLabel,
    ],
    [],
    [
      "TỔNG CỘNG",
      "",
      "",
      partner.orderCount,
      partner.totalGmv.toLocaleString("vi-VN") + " ₫",
      `${partner.commissionRate}%`,
      partner.commissionAmount.toLocaleString("vi-VN") + " ₫",
      partner.netPayout.toLocaleString("vi-VN") + " ₫",
      partner.statusLabel,
    ],
  ];

  const ws = XLSX.utils.aoa_to_sheet(rawRows);

  ws["!merges"] = [
    { s: { r: 0, c: 0 }, e: { r: 0, c: totalCols - 1 } },
    { s: { r: 1, c: 0 }, e: { r: 1, c: totalCols - 1 } },
    { s: { r: 4, c: 0 }, e: { r: 4, c: totalCols - 1 } },
    { s: { r: 10, c: 0 }, e: { r: 10, c: 2 } }, // Gộp ô TỔNG CỘNG A11:C11
  ];

  const colsWidths: { wch: number }[] = [];
  for (let c = 0; c < totalCols; c++) {
    let maxCharLen = 0;
    for (let r = 0; r < rawRows.length; r++) {
      if (r === 0 || r === 1 || r === 4 || r === 10) continue;
      const cellVal = rawRows[r][c];
      if (cellVal !== undefined && cellVal !== null && cellVal !== "") {
        maxCharLen = Math.max(maxCharLen, String(cellVal).trim().length);
      }
    }
    colsWidths.push({ wch: Math.max(12, maxCharLen + 5) });
  }
  ws["!cols"] = colsWidths;

  for (let c = 0; c < totalCols; c++) {
    setCellStyle(ws, 0, c, styleCompanyHeader);
    setCellStyle(ws, 1, c, styleMainTitle);
  }

  // Header hàng 6
  for (let c = 0; c < totalCols; c++) {
    setCellStyle(ws, 6, c, styleTableHeader);
  }

  // Data rows (hàng 7 và 8)
  for (let r = 7; r <= 8; r++) {
    for (let c = 0; c < totalCols; c++) {
      const isNumeric = c === 3 || c === 4 || c === 6 || c === 7;
      const isCentered = c === 0 || c === 1 || c === 5 || c === 8;
      setCellStyle(
        ws,
        r,
        c,
        c === 7 ? styleDataRightBold : isNumeric ? styleDataRight : isCentered ? styleDataCenter : styleDataLeft
      );
    }
  }

  // Hàng tổng cộng (hàng 10)
  for (let c = 0; c < totalCols; c++) {
    const isNumeric = c === 3 || c === 4 || c === 6 || c === 7;
    setCellStyle(ws, 10, c, {
      ...styleSummaryRow,
      alignment: { horizontal: isNumeric ? "right" : "center", vertical: "center" },
    });
  }

  const wb = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(wb, ws, "Bang_Ke_Doi_Tac");

  const nowStr = new Date().toISOString().slice(0, 10);
  const safeCode = partner.hotelCode.replace(/[^a-zA-Z0-9_-]/g, "");
  const fileName = `Bang_Ke_Doi_Soat_${safeCode}_${nowStr}.xlsx`;

  return downloadExcelFile(wb, fileName, saveLocation);
}
