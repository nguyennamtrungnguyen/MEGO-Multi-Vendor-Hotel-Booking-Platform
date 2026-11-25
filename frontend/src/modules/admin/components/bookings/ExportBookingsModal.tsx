import React, { useState } from "react";
import { toast } from "react-toastify";
import type { BookingDetailItem } from "./BookingDetailDrawer";
import { exportBookingsToExcel } from "../../../../utils/excelExport";

interface ExportBookingsModalProps {
  isOpen: boolean;
  onClose: () => void;
  filteredOrders: BookingDetailItem[];
  allOrders: BookingDetailItem[];
}

export const ExportBookingsModal: React.FC<ExportBookingsModalProps> = ({
  isOpen,
  onClose,
  filteredOrders,
  allOrders,
}) => {
  const todayStr = new Date().toISOString().slice(0, 10).replace(/-/g, "");
  const defaultFileName = `danh-sach-don-dat-phong-mego-${todayStr}`;

  // Destination: "downloads" (default) or "custom" (browser file picker)
  const [saveLocation, setSaveLocation] = useState<"downloads" | "custom">("downloads");
  // Scope: "filtered" or "all"
  const [exportScope, setExportScope] = useState<"filtered" | "all">("filtered");
  // Format: "xlsx" or "standard_csv"
  const [fileFormat, setFileFormat] = useState<"xlsx" | "standard_csv">("xlsx");
  // Custom file name
  const [fileName, setFileName] = useState(defaultFileName);
  const [exporting, setExporting] = useState(false);

  if (!isOpen) return null;

  const handleExport = async () => {
    setExporting(true);
    try {
      const dataToExport = exportScope === "filtered" ? filteredOrders : allOrders;
      if (dataToExport.length === 0) {
        toast.warning("Không có dữ liệu đơn đặt phòng nào để xuất!");
        setExporting(false);
        return;
      }

      if (fileFormat === "xlsx") {
        const success = await exportBookingsToExcel({
          orders: dataToExport,
          scopeLabel: exportScope === "filtered" ? `Bộ lọc hiện tại (${dataToExport.length} đơn)` : `Tất cả đơn hệ thống (${dataToExport.length} đơn)`,
          suggestedFileName: fileName.trim() || defaultFileName,
          saveLocation,
        });
        if (success) {
          toast.success(`Đã xuất báo cáo Excel (.xlsx) danh sách ${dataToExport.length} đơn đặt phòng thành công!`);
          onClose();
        }
        return;
      }

      // Xuất định dạng CSV tiêu chuẩn
      const headers = [
        "Mã đặt phòng",
        "Tên khách hàng",
        "Số điện thoại",
        "Email",
        "Khách sạn",
        "Hạng phòng",
        "Ngày nhận phòng",
        "Ngày trả phòng",
        "Số đêm",
        "Số phòng",
        "Tổng tiền (VNĐ)",
        "Phương thức thanh toán",
        "Trạng thái thanh toán",
        "Trạng thái đặt phòng",
        "Kênh đặt",
        "Ngày tạo đơn",
      ];

      const rows = dataToExport.map((o) => [
        o.bookingCode,
        `"${(o.customerName || "").replace(/"/g, '""')}"`,
        `"${(o.customerPhone || "").replace(/"/g, '""')}"`,
        `"${(o.customerEmail || "").replace(/"/g, '""')}"`,
        `"${(o.hotelName || "").replace(/"/g, '""')}"`,
        `"${(o.roomType || "").replace(/"/g, '""')}"`,
        o.checkIn,
        o.checkOut,
        o.numberOfNights || 1,
        o.numberOfRooms || 1,
        o.totalAmount || 0,
        `"${(o.paymentMethod || "VNPAY").replace(/"/g, '""')}"`,
        `"${(o.paymentStatus || "").replace(/"/g, '""')}"`,
        `"${(o.bookingStatus || "").replace(/"/g, '""')}"`,
        `"${(o.channel || "MEGO_WEB").replace(/"/g, '""')}"`,
        `"${(o.createdAt || "").replace(/"/g, '""')}"`,
      ]);

      const csvContent = "\uFEFF" + [headers.join(","), ...rows.map((e) => e.join(","))].join("\r\n");
      const blob = new Blob([csvContent], { type: "text/csv;charset=utf-8;" });
      const finalFileName = `${fileName.trim() || defaultFileName}.csv`;

      if (saveLocation === "custom" && "showSaveFilePicker" in window) {
        try {
          const fileHandle = await (window as any).showSaveFilePicker({
            suggestedName: finalFileName,
            types: [
              {
                description: "Tệp CSV (*.csv)",
                accept: { "text/csv": [".csv"] },
              },
            ],
          });
          const writableStream = await fileHandle.createWritable();
          await writableStream.write(blob);
          await writableStream.close();

          toast.success(
            `Đã lưu thành công tệp danh sách ${dataToExport.length} đơn đặt phòng vào vị trí bạn đã chọn!`
          );
          onClose();
          return;
        } catch (pickerErr: any) {
          if (pickerErr.name === "AbortError") {
            toast.info("Đã hủy chọn vị trí lưu tệp.");
            setExporting(false);
            return;
          }
          console.warn("showSaveFilePicker error, falling back to download:", pickerErr);
        }
      }

      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.setAttribute("download", finalFileName);
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
      URL.revokeObjectURL(url);

      toast.success(
        `Đã xuất tệp thành công vào thư mục Downloads (${dataToExport.length} đơn đặt phòng)!`
      );
      onClose();
    } catch (err) {
      console.error("Lỗi xuất file:", err);
      toast.error("Không thể xuất tệp danh sách đơn đặt phòng. Vui lòng thử lại!");
    } finally {
      setExporting(false);
    }
  };

  const hasNativePicker = typeof window !== "undefined" && "showSaveFilePicker" in window;

  return (
    <div className="fixed inset-0 z-50 overflow-y-auto bg-slate-900/60 backdrop-blur-xs flex items-center justify-center p-4 animate-in fade-in duration-150">
      <div className="bg-white w-full max-w-lg rounded-3xl shadow-2xl border border-slate-200 overflow-hidden flex flex-col my-8 animate-in zoom-in-95 duration-150">
        {/* Header */}
        <div className="p-5 px-6 bg-slate-50 border-b border-slate-200 flex items-center justify-between">
          <div className="flex items-center gap-2.5">
            <div className="w-9 h-9 rounded-xl bg-blue-100 text-blue-700 flex items-center justify-center text-base">
              📥
            </div>
            <div>
              <h2 className="text-sm font-black text-slate-900">
                Xuất danh sách đơn đặt phòng
              </h2>
              <p className="text-[11px] text-slate-500">
                Tùy chọn vị trí lưu, định dạng và phạm vi dữ liệu
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            className="w-8 h-8 rounded-full bg-slate-200/80 hover:bg-slate-300 text-slate-700 flex items-center justify-center font-bold text-sm cursor-pointer"
          >
            ✕
          </button>
        </div>

        {/* Modal Form */}
        <div className="p-6 space-y-5 text-xs">
          {/* 1. Chọn vị trí lưu tệp */}
          <div className="space-y-2">
            <label className="font-bold text-slate-800 block">
              1. Nơi lưu tệp xuất:
            </label>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
              {/* Option 1: Downloads (Default) */}
              <button
                type="button"
                onClick={() => setSaveLocation("downloads")}
                className={`p-3.5 rounded-2xl border text-left transition-all cursor-pointer flex flex-col justify-between ${
                  saveLocation === "downloads"
                    ? "border-blue-600 bg-blue-50/70 ring-2 ring-blue-500/20 text-blue-900"
                    : "border-slate-200 hover:border-slate-300 bg-white text-slate-700"
                }`}
              >
                <div className="flex items-center justify-between mb-1">
                  <span className="font-bold text-xs flex items-center gap-1.5">
                    <span>📂</span>
                    <span>Thư mục Downloads</span>
                  </span>
                  <span className="text-[10px] font-bold px-1.5 py-0.5 rounded bg-blue-100 text-blue-800">
                    Mặc định
                  </span>
                </div>
                <p className="text-[11px] text-slate-500 leading-snug">
                  Trình duyệt tự động lưu vào thư mục Downloads của máy tính.
                </p>
              </button>

              {/* Option 2: Custom Location (File Picker) */}
              <button
                type="button"
                onClick={() => setSaveLocation("custom")}
                className={`p-3.5 rounded-2xl border text-left transition-all cursor-pointer flex flex-col justify-between ${
                  saveLocation === "custom"
                    ? "border-blue-600 bg-blue-50/70 ring-2 ring-blue-500/20 text-blue-900"
                    : "border-slate-200 hover:border-slate-300 bg-white text-slate-700"
                }`}
              >
                <div className="flex items-center justify-between mb-1">
                  <span className="font-bold text-xs flex items-center gap-1.5">
                    <span>🗂️</span>
                    <span>Chọn thư mục lưu</span>
                  </span>
                  {hasNativePicker ? (
                    <span className="text-[10px] font-bold px-1.5 py-0.5 rounded bg-emerald-100 text-emerald-800">
                      Save As...
                    </span>
                  ) : (
                    <span className="text-[10px] font-bold px-1.5 py-0.5 rounded bg-slate-100 text-slate-600">
                      Tự động
                    </span>
                  )}
                </div>
                <p className="text-[11px] text-slate-500 leading-snug">
                  Mở hộp thoại để duyệt và chọn thư mục lưu bất kỳ trên ổ đĩa.
                </p>
              </button>
            </div>
          </div>

          {/* 2. Phạm vi dữ liệu */}
          <div className="space-y-2">
            <label className="font-bold text-slate-800 block">
              2. Phạm vi dữ liệu xuất:
            </label>
            <div className="grid grid-cols-2 gap-2.5">
              <label
                className={`p-3 rounded-xl border flex items-center gap-2.5 cursor-pointer transition-colors ${
                  exportScope === "filtered"
                    ? "border-blue-600 bg-blue-50/50 font-bold text-blue-900"
                    : "border-slate-200 bg-white text-slate-700"
                }`}
              >
                <input
                  type="radio"
                  name="scope"
                  checked={exportScope === "filtered"}
                  onChange={() => setExportScope("filtered")}
                  className="accent-blue-600"
                />
                <div>
                  <div className="text-xs">Theo bộ lọc hiện tại</div>
                  <div className="text-[10px] font-normal text-slate-500">
                    {filteredOrders.length} đơn đặt phòng
                  </div>
                </div>
              </label>

              <label
                className={`p-3 rounded-xl border flex items-center gap-2.5 cursor-pointer transition-colors ${
                  exportScope === "all"
                    ? "border-blue-600 bg-blue-50/50 font-bold text-blue-900"
                    : "border-slate-200 bg-white text-slate-700"
                }`}
              >
                <input
                  type="radio"
                  name="scope"
                  checked={exportScope === "all"}
                  onChange={() => setExportScope("all")}
                  className="accent-blue-600"
                />
                <div>
                  <div className="text-xs">Tất cả đơn hệ thống</div>
                  <div className="text-[10px] font-normal text-slate-500">
                    {allOrders.length} đơn đặt phòng
                  </div>
                </div>
              </label>
            </div>
          </div>

          {/* 3. Định dạng tệp */}
          <div className="space-y-2">
            <label className="font-bold text-slate-800 block">
              3. Định dạng bảng tính:
            </label>
            <div className="grid grid-cols-2 gap-2.5">
              <label
                className={`p-3 rounded-xl border flex items-center gap-2.5 cursor-pointer transition-colors ${
                  fileFormat === "xlsx"
                    ? "border-blue-600 bg-blue-50/50 font-bold text-blue-900"
                    : "border-slate-200 bg-white text-slate-700"
                }`}
              >
                <input
                  type="radio"
                  name="format"
                  checked={fileFormat === "xlsx"}
                  onChange={() => setFileFormat("xlsx")}
                  className="accent-blue-600"
                />
                <div>
                  <div className="text-xs">Microsoft Excel (.xlsx)</div>
                  <div className="text-[10px] font-normal text-slate-500">
                    Khuyên dùng (Định dạng chuẩn, AutoFit)
                  </div>
                </div>
              </label>

              <label
                className={`p-3 rounded-xl border flex items-center gap-2.5 cursor-pointer transition-colors ${
                  fileFormat === "standard_csv"
                    ? "border-blue-600 bg-blue-50/50 font-bold text-blue-900"
                    : "border-slate-200 bg-white text-slate-700"
                }`}
              >
                <input
                  type="radio"
                  name="format"
                  checked={fileFormat === "standard_csv"}
                  onChange={() => setFileFormat("standard_csv")}
                  className="accent-blue-600"
                />
                <div>
                  <div className="text-xs">Tệp CSV (.csv)</div>
                  <div className="text-[10px] font-normal text-slate-500">
                    Dành cho tích hợp hệ thống
                  </div>
                </div>
              </label>
            </div>
          </div>

          {/* 4. Tên tệp xuất */}
          <div className="space-y-1.5">
            <label className="font-bold text-slate-800 block">
              4. Tên tệp tin:
            </label>
            <div className="flex items-center rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 focus-within:border-blue-500 focus-within:bg-white transition-all">
              <input
                type="text"
                value={fileName}
                onChange={(e) => setFileName(e.target.value)}
                placeholder="Nhập tên tệp..."
                className="w-full bg-transparent text-xs font-semibold text-slate-800 outline-none"
              />
              <span className="font-mono text-slate-400 text-xs shrink-0">.csv</span>
            </div>
          </div>
        </div>

        {/* Modal Actions */}
        <div className="p-4 px-6 bg-slate-50 border-t border-slate-200 flex items-center justify-end gap-2.5">
          <button
            type="button"
            onClick={onClose}
            disabled={exporting}
            className="px-4 py-2 rounded-xl text-xs font-bold text-slate-600 hover:bg-slate-200/70 transition-colors cursor-pointer"
          >
            Hủy
          </button>
          <button
            type="button"
            onClick={handleExport}
            disabled={exporting}
            className="px-5 py-2 rounded-xl text-xs font-bold text-white bg-blue-600 hover:bg-blue-700 shadow-xs transition-colors flex items-center gap-2 cursor-pointer disabled:opacity-50"
          >
            {exporting ? (
              <>
                <span className="animate-spin">⏳</span>
                <span>Đang xử lý xuất...</span>
              </>
            ) : (
              <>
                <span>📥</span>
                <span>
                  {saveLocation === "custom" && hasNativePicker
                    ? "Chọn vị trí & Xuất tệp"
                    : "Xuất vào Downloads"}
                </span>
              </>
            )}
          </button>
        </div>
      </div>
    </div>
  );
};

export default ExportBookingsModal;
