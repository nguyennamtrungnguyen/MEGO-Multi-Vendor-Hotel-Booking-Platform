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

/** Tải xuống hoặc mở hộp thoại lưu file Excel .xlsx */
export async function downloadExcelFile(workbook: XLSX.WorkBook, fileName: string): Promise<boolean> {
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

  if (typeof win.showSaveFilePicker === "function") {
    try {
      const fileHandle = await win.showSaveFilePicker({
        suggestedName: fileName,
        startIn: "downloads",
        types: [
          {
            description: "Báo cáo Microsoft Excel (.xlsx)",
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
    } catch (err: unknown) {
      if (err instanceof DOMException && err.name === "AbortError") {
        return false; // Người dùng chủ động hủy lưu file
      }
      console.warn("Không thể mở hộp thoại chọn thư mục, chuyển sang tải mặc định:", err);
    }
  }

  // Fallback: Tự động tải qua thẻ link
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.setAttribute("download", fileName);
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
  return true;
}

/**
 * Xuất BÁO CÁO TỔNG QUAN HỆ THỐNG & HOẠT ĐỘNG TOÀN SÀN MEGO định dạng .xlsx
 * - AutoFit độ rộng cột có padding 4-5 ký tự (đặc biệt cột C không bị cắt chữ).
 * - Gộp ô (Merge cells) tiêu đề chính và tiêu đề các mục (I -> IV) từ cột A đến cột G.
 * - In đậm (Bold) tiêu đề, header, số liệu quan trọng.
 * - Căn phải cho số liệu tiền tệ/doanh thu.
 * - UTF-8 hiển thị chuẩn tiếng Việt 100%.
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

  const totalCols = 7; // Từ cột A đến cột G

  // Cấu trúc dữ liệu theo từng hàng (rawRows)
  const rawRows: (string | number | undefined)[][] = [];

  // 1. Tiêu đề chính
  const mainTitleRow = rawRows.length;
  rawRows.push(["BÁO CÁO TỔNG QUAN HỆ THỐNG & HOẠT ĐỘNG TOÀN SÀN MEGO"]);

  // 2. Metadata kỳ báo cáo
  rawRows.push(["Kỳ báo cáo:", periodDisplay]);
  rawRows.push(["Thời gian kết xuất:", nowStr]);
  rawRows.push([]); // Dòng trống ngăn cách

  // 3. Mục I: Chỉ số KPI toàn sàn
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

  // 4. Mục II: Xu hướng GMV & Doanh thu hoa hồng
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

  // 5. Mục III: Phân bổ doanh thu theo khu vực trọng điểm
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

  // 6. Mục IV: Danh sách hồ sơ đối tác & khách sạn chờ thẩm định
  const section4TitleRow = rawRows.length;
  rawRows.push(["IV. DANH SÁCH HỒ SƠ ĐỐI TÁC & KHÁCH SẠN CHỜ THẨM ĐỊNH"]);
  const section4HeaderRow = rawRows.length;
  rawRows.push([
    "Mã hồ sơ",
    "Loại hình",
    "Tên đối tác / Khách sạn",
    "Phân khúc",
    "Khu vực",
    "Tiến độ",
    "Trạng thái pháp lý",
  ]);
  const section4DataStart = rawRows.length;
  pendingPartners.forEach((p) => {
    rawRows.push([
      p.code,
      p.type === "PARTNER" ? "Hồ sơ Đối tác" : "Cơ sở Khách sạn",
      p.name,
      p.category,
      p.region,
      p.progress || "Đang kiểm tra",
      p.legalStatus === "valid" ? "Hợp lệ" : "Cần bổ sung / Lỗi",
    ]);
  });
  const section4DataEnd = rawRows.length - 1;

  // Tập hợp các dòng tiêu đề được gộp ô (để loại trừ khi tính độ rộng cột A)
  const mergedRows = [section1TitleRow, section2TitleRow, section3TitleRow, section4TitleRow];
  const mergedRowSet = new Set([mainTitleRow, ...mergedRows]);

  // Khởi tạo Worksheet
  const ws = XLSX.utils.aoa_to_sheet(rawRows);

  // ── 1. THIẾT LẬP GỘP Ô (MERGE CELLS) TỪ CỘT A ĐẾN CỘT G ──
  ws["!merges"] = [
    // Tiêu đề chính: Hàng 1, cột A -> G (index 0 -> 6)
    { s: { r: mainTitleRow, c: 0 }, e: { r: mainTitleRow, c: totalCols - 1 } },
    // Tiêu đề các mục I, II, III, IV: cột A -> G
    ...mergedRows.map((r) => ({
      s: { r, c: 0 },
      e: { r, c: totalCols - 1 },
    })),
  ];

  // ── 2. TÍNH TOÁN ĐỘ RỘNG CỘT TỰ ĐỘNG (AUTOFIT + PADDING 4-5 KÝ TỰ) ──
  const colsWidths: { wch: number }[] = [];
  for (let c = 0; c < totalCols; c++) {
    let maxCharLen = 0;
    for (let r = 0; r < rawRows.length; r++) {
      // BỎ QUA các dòng tiêu đề đã gộp ô (tránh làm cột A bị bè rộng bất hợp lý)
      if (mergedRowSet.has(r)) continue;

      const cellVal = rawRows[r][c];
      if (cellVal !== undefined && cellVal !== null && cellVal !== "") {
        const str = String(cellVal).trim();
        maxCharLen = Math.max(maxCharLen, str.length);
      }
    }
    // Độ rộng = Độ dài chuỗi lớn nhất + 5 ký tự padding (tối thiểu 14 ký tự)
    const finalWidth = Math.max(14, maxCharLen + 5);
    colsWidths.push({ wch: finalWidth });
  }
  ws["!cols"] = colsWidths;

  // ── 3. ĐỊNH DẠNG STYLES (BOLD, MÀU SẮC, BORDER, CĂN LỀ) ──
  const thinBorder = {
    top: { style: "thin", color: { rgb: "CBD5E1" } },
    bottom: { style: "thin", color: { rgb: "CBD5E1" } },
    left: { style: "thin", color: { rgb: "CBD5E1" } },
    right: { style: "thin", color: { rgb: "CBD5E1" } },
  };

  const styleMainTitle = {
    font: { name: "Calibri", sz: 14, bold: true, color: { rgb: "FFFFFF" } },
    fill: { fgColor: { rgb: "1E40AF" } }, // Deep Royal Blue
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

  const styleDataRightBold = {
    font: { name: "Calibri", sz: 10, bold: true, color: { rgb: "0F172A" } },
    alignment: { horizontal: "right", vertical: "center" },
    border: thinBorder,
  };

  const styleDataRight = {
    font: { name: "Calibri", sz: 10, color: { rgb: "334155" } },
    alignment: { horizontal: "right", vertical: "center" },
    border: thinBorder,
  };

  // Helper gán style an toàn cho ô
  const setCellStyle = (r: number, c: number, style: any) => {
    const ref = XLSX.utils.encode_cell({ r, c });
    if (!ws[ref]) {
      ws[ref] = { v: rawRows[r]?.[c] ?? "", t: "s" };
    }
    ws[ref].s = style;
  };

  // Áp dụng Style cho Tiêu đề chính (toàn dải A1:G1)
  for (let c = 0; c < totalCols; c++) {
    setCellStyle(mainTitleRow, c, styleMainTitle);
  }

  // Áp dụng Style cho Metadata
  setCellStyle(1, 0, { font: { name: "Calibri", sz: 10, italic: true, color: { rgb: "64748B" } } });
  setCellStyle(1, 1, { font: { name: "Calibri", sz: 10, bold: true, color: { rgb: "0F172A" } } });
  setCellStyle(2, 0, { font: { name: "Calibri", sz: 10, italic: true, color: { rgb: "64748B" } } });
  setCellStyle(2, 1, { font: { name: "Calibri", sz: 10, bold: true, color: { rgb: "0F172A" } } });

  // Áp dụng Style cho các Section Titles (trải dài từ A -> G)
  mergedRows.forEach((r) => {
    for (let c = 0; c < totalCols; c++) {
      setCellStyle(r, c, styleSectionTitle);
    }
  });

  // Áp dụng Style cho Table Headers
  [section1HeaderRow, section2HeaderRow, section3HeaderRow, section4HeaderRow].forEach((r) => {
    const colsInHeader = rawRows[r]?.length || 0;
    for (let c = 0; c < colsInHeader; c++) {
      setCellStyle(r, c, styleTableHeader);
    }
  });

  // Áp dụng Style cho Dữ liệu Mục I (KPI toàn sàn)
  for (let r = section1DataStart; r <= section1DataEnd; r++) {
    setCellStyle(r, 0, styleDataCenter); // Mã chỉ số
    setCellStyle(r, 1, styleDataLeft); // Tên chỉ số
    setCellStyle(r, 2, styleDataRightBold); // Giá trị (20.850.000 / ...) -> căn phải in đậm
    setCellStyle(r, 3, styleDataCenter); // Đơn vị
    setCellStyle(r, 4, styleDataCenter); // Biến động
  }

  // Áp dụng Style cho Dữ liệu Mục II (Xu hướng GMV)
  for (let r = section2DataStart; r <= section2DataEnd; r++) {
    setCellStyle(r, 0, styleDataCenter); // Mốc thời gian
    setCellStyle(r, 1, styleDataRightBold); // GMV -> căn phải in đậm
    setCellStyle(r, 2, styleDataRightBold); // Doanh thu -> căn phải in đậm
  }

  // Áp dụng Style cho Dữ liệu Mục III (Phân bổ khu vực)
  for (let r = section3DataStart; r <= section3DataEnd; r++) {
    setCellStyle(r, 0, styleDataLeft); // Thành phố
    setCellStyle(r, 1, styleDataRightBold); // Doanh thu -> căn phải in đậm
    setCellStyle(r, 2, styleDataRight); // Tỷ trọng -> căn phải
  }

  // Áp dụng Style cho Dữ liệu Mục IV (Hồ sơ đối tác)
  for (let r = section4DataStart; r <= section4DataEnd; r++) {
    setCellStyle(r, 0, { ...styleDataCenter, font: { name: "Calibri", sz: 10, bold: true, color: { rgb: "2563EB" } } }); // Mã hồ sơ
    setCellStyle(r, 1, styleDataCenter); // Loại hình
    setCellStyle(r, 2, styleDataLeft); // Tên đối tác / Khách sạn
    setCellStyle(r, 3, styleDataLeft); // Phân khúc
    setCellStyle(r, 4, styleDataCenter); // Khu vực
    setCellStyle(r, 5, styleDataLeft); // Tiến độ
    setCellStyle(r, 6, styleDataCenter); // Trạng thái pháp lý
  }

  // Khởi tạo Workbook và kết xuất file .xlsx
  const wb = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(wb, ws, "Tổng Quan Hệ Thống");

  const finalFileName = `Bao_Cao_Tong_Quan_MeGo_${periodLabel}.xlsx`;
  return downloadExcelFile(wb, finalFileName);
}

/**
 * Xuất BẢNG KÊ ĐỐI SOÁT TÀI CHÍNH & PAYOUT ĐỐI TÁC định dạng .xlsx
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

  // Hàng tổng cộng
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

  // Gộp ô tiêu đề đầu bảng
  ws["!merges"] = [
    { s: { r: 0, c: 0 }, e: { r: 0, c: totalCols - 1 } },
    { s: { r: 1, c: 0 }, e: { r: 1, c: totalCols - 1 } },
    { s: { r: summaryRowIdx + 1, c: 0 }, e: { r: summaryRowIdx + 1, c: 3 } }, // Gộp 4 ô đầu của hàng TỔNG CỘNG
  ];

  // AutoFit độ rộng cột có padding 4-5 ký tự (bỏ qua hàng 0, 1)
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
  const thinBorder = {
    top: { style: "thin", color: { rgb: "CBD5E1" } },
    bottom: { style: "thin", color: { rgb: "CBD5E1" } },
    left: { style: "thin", color: { rgb: "CBD5E1" } },
    right: { style: "thin", color: { rgb: "CBD5E1" } },
  };

  for (let c = 0; c < totalCols; c++) {
    const ref0 = XLSX.utils.encode_cell({ r: 0, c });
    if (!ws[ref0]) ws[ref0] = { v: "", t: "s" };
    ws[ref0].s = {
      font: { name: "Calibri", sz: 12, bold: true, color: { rgb: "475569" } },
      alignment: { horizontal: "center", vertical: "center" },
    };

    const ref1 = XLSX.utils.encode_cell({ r: 1, c });
    if (!ws[ref1]) ws[ref1] = { v: "", t: "s" };
    ws[ref1].s = {
      font: { name: "Calibri", sz: 14, bold: true, color: { rgb: "1E40AF" } },
      fill: { fgColor: { rgb: "EFF6FF" } },
      alignment: { horizontal: "center", vertical: "center" },
    };
  }

  // Header bảng (Hàng 7, index 7)
  const headerRowIdx = 7;
  for (let c = 0; c < totalCols; c++) {
    const ref = XLSX.utils.encode_cell({ r: headerRowIdx, c });
    if (ws[ref]) {
      ws[ref].s = {
        font: { name: "Calibri", sz: 10, bold: true, color: { rgb: "0F172A" } },
        fill: { fgColor: { rgb: "F1F5F9" } },
        alignment: { horizontal: "center", vertical: "center" },
        border: thinBorder,
      };
    }
  }

  // Data rows
  const dataStart = 8;
  const dataEnd = 8 + partners.length - 1;
  for (let r = dataStart; r <= dataEnd; r++) {
    for (let c = 0; c < totalCols; c++) {
      const ref = XLSX.utils.encode_cell({ r, c });
      if (ws[ref]) {
        const isNumericCol = c === 4 || c === 5 || c === 7 || c === 8;
        ws[ref].s = {
          font: { name: "Calibri", sz: 10, bold: isNumericCol, color: { rgb: "334155" } },
          alignment: {
            horizontal: isNumericCol ? "right" : c === 0 || c === 1 || c === 6 || c === 9 ? "center" : "left",
            vertical: "center",
          },
          border: thinBorder,
        };
      }
    }
  }

  // Hàng tổng cộng
  const sumRow = summaryRowIdx + 1;
  for (let c = 0; c < totalCols; c++) {
    const ref = XLSX.utils.encode_cell({ r: sumRow, c });
    if (ws[ref]) {
      const isNumericCol = c === 4 || c === 5 || c === 7 || c === 8;
      ws[ref].s = {
        font: { name: "Calibri", sz: 10, bold: true, color: { rgb: "0F172A" } },
        fill: { fgColor: { rgb: "FEF3C7" } }, // Vàng nhạt nổi bật
        alignment: {
          horizontal: isNumericCol ? "right" : "center",
          vertical: "center",
        },
        border: thinBorder,
      };
    }
  }

  const wb = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(wb, ws, "Doi_Soat_Tai_Chinh");
  const fileName = `Bao_Cao_Doi_Soat_Tai_Chinh_MeGo_${fileNameSuffix}.xlsx`;
  return downloadExcelFile(wb, fileName);
}
