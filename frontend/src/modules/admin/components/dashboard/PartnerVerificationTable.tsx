import React, { useState, useMemo } from "react";
import { Link } from "react-router-dom";
import { toast } from "react-toastify";
import adminApi from "../../services/adminApi";

export interface UnifiedVerificationItem {
  id: string;
  code: string;
  name: string;
  category: string;
  region: string;
  type: "PARTNER" | "HOTEL";
  legalStatus: "valid" | "missing_pccc" | "needs_revision" | "invalid";
  legalStatusLabel?: string;
  submittedAt?: string;
  status?: string;
  progress?: string;
  roomCount?: number;
  contactPerson?: string;
  phone?: string;
  starRating?: number;
  partnerName?: string;
}

interface PartnerVerificationTableProps {
  items?: UnifiedVerificationItem[];
  partnerCount?: number;
  hotelCount?: number;
  onActionSuccess?: () => void;
}

const PROCESSED_STORAGE_KEY = "mego_dashboard_processed_verification_ids";

const getProcessedIds = (): string[] => {
  try {
    const raw = localStorage.getItem(PROCESSED_STORAGE_KEY);
    return raw ? JSON.parse(raw) : [];
  } catch {
    return [];
  }
};

const addProcessedId = (id: string) => {
  try {
    const current = getProcessedIds();
    if (!current.includes(id)) {
      localStorage.setItem(PROCESSED_STORAGE_KEY, JSON.stringify([...current, id]));
    }
  } catch {
    // ignore storage errors
  }
};

export const PartnerVerificationTable: React.FC<PartnerVerificationTableProps> = ({
  items: externalItems = [],
  onActionSuccess,
}) => {
  const [activeTab, setActiveTab] = useState<"ALL" | "PARTNER" | "HOTEL">("ALL");
  const [processingId, setProcessingId] = useState<string | null>(null);

  // Filter out already processed items from local state
  const rawItems = useMemo(() => {
    const processed = getProcessedIds();
    return externalItems.filter((item) => !processed.includes(`${item.type}_${item.id}`));
  }, [externalItems]);

  const partnerItems = useMemo(
    () => rawItems.filter((i) => i.type === "PARTNER"),
    [rawItems]
  );
  const hotelItems = useMemo(
    () => rawItems.filter((i) => i.type === "HOTEL"),
    [rawItems]
  );

  const displayedItems = useMemo(() => {
    if (activeTab === "PARTNER") return partnerItems;
    if (activeTab === "HOTEL") return hotelItems;
    return rawItems;
  }, [activeTab, partnerItems, hotelItems, rawItems]);

  const handleApprove = async (item: UnifiedVerificationItem) => {
    if (processingId) return;
    setProcessingId(item.id);
    try {
      if (item.type === "HOTEL") {
        await adminApi.updateHotelStatus(
          item.id,
          "APPROVED",
          "Phê duyệt nhanh cơ sở lưu trú từ Trang chủ Tổng quan Admin"
        );
        toast.success(`Đã phê duyệt cơ sở lưu trú "${item.name}" thành công!`);
      } else {
        await adminApi.verifyPartner(
          item.id,
          "approve",
          undefined,
          "Phê duyệt nhanh hồ sơ đối tác từ Trang chủ Tổng quan Admin"
        );
        toast.success(`Đã phê duyệt hồ sơ đối tác "${item.name}" thành công!`);
      }
      addProcessedId(`${item.type}_${item.id}`);
      // Notify other parts like sidebar
      window.dispatchEvent(new Event("mego_admin_counts_changed"));
      onActionSuccess?.();
    } catch (err) {
      console.warn("Lỗi khi phê duyệt:", err);
      toast.error(`Không thể phê duyệt "${item.name}". Vui lòng thử lại.`);
    } finally {
      setProcessingId(null);
    }
  };

  const handleRequestDocs = async (item: UnifiedVerificationItem) => {
    if (processingId) return;
    setProcessingId(item.id);
    try {
      if (item.type === "HOTEL") {
        await adminApi.updateHotelStatus(
          item.id,
          "NEEDS_REVISION",
          "Yêu cầu bổ sung hồ sơ cơ sở lưu trú"
        );
        toast.info(`Đã gửi yêu cầu bổ sung hồ sơ đến cơ sở "${item.name}".`);
      } else {
        await adminApi.verifyPartner(
          item.id,
          "request_docs",
          undefined,
          "Yêu cầu bổ sung hồ sơ PCCC & chứng từ pháp lý"
        );
        toast.info(`Đã gửi yêu cầu bổ sung hồ sơ PCCC đến đối tác "${item.name}".`);
      }
      window.dispatchEvent(new Event("mego_admin_counts_changed"));
      onActionSuccess?.();
    } catch (err) {
      console.warn("Lỗi khi yêu cầu bổ sung:", err);
    } finally {
      setProcessingId(null);
    }
  };

  const handleDismiss = async (item: UnifiedVerificationItem) => {
    if (processingId) return;
    setProcessingId(item.id);
    try {
      if (item.type === "HOTEL") {
        await adminApi.updateHotelStatus(
          item.id,
          "REJECTED",
          "Từ chối hồ sơ khách sạn từ bảng thẩm định nhanh"
        );
      } else {
        await adminApi.verifyPartner(
          item.id,
          "reject",
          "Từ chối từ bảng thẩm định nhanh",
          "Hồ sơ chưa đáp ứng đủ tiêu chuẩn"
        );
      }
      addProcessedId(`${item.type}_${item.id}`);
      toast.warn(`Đã từ chối hồ sơ "${item.name}".`);
      window.dispatchEvent(new Event("mego_admin_counts_changed"));
      onActionSuccess?.();
    } catch (err) {
      console.warn("Lỗi khi từ chối:", err);
    } finally {
      setProcessingId(null);
    }
  };

  return (
    <div className="bg-white rounded-2xl p-5 border border-slate-200/80 shadow-2xs flex flex-col justify-between">
      {/* Header with Title and Tabs */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 mb-4 pb-3 border-b border-slate-100">
        <div className="flex items-center gap-2.5 flex-wrap">
          <h3 className="text-base font-black text-slate-900 tracking-tight">
            Hồ sơ Đối tác &amp; Khách sạn chờ thẩm định
          </h3>
          <span className="text-[11px] font-bold text-rose-700 bg-rose-50 px-2.5 py-0.5 rounded-full border border-rose-200/70">
            {rawItems.length} yêu cầu mới
          </span>
        </div>

        {/* Tab Filters */}
        <div className="flex items-center gap-1.5 self-start sm:self-auto bg-slate-100 p-1 rounded-xl text-xs font-semibold">
          <button
            type="button"
            onClick={() => setActiveTab("ALL")}
            className={`px-3 py-1 rounded-lg transition-all cursor-pointer ${activeTab === "ALL"
              ? "bg-white text-blue-700 shadow-2xs font-bold"
              : "text-slate-600 hover:text-slate-900"
              }`}
          >
            Tất cả ({rawItems.length})
          </button>
          <button
            type="button"
            onClick={() => setActiveTab("PARTNER")}
            className={`px-3 py-1 rounded-lg transition-all cursor-pointer ${activeTab === "PARTNER"
              ? "bg-white text-blue-700 shadow-2xs font-bold"
              : "text-slate-600 hover:text-slate-900"
              }`}
          >
            Đối tác ({partnerItems.length})
          </button>
          <button
            type="button"
            onClick={() => setActiveTab("HOTEL")}
            className={`px-3 py-1 rounded-lg transition-all cursor-pointer ${activeTab === "HOTEL"
              ? "bg-white text-amber-700 shadow-2xs font-bold"
              : "text-slate-600 hover:text-slate-900"
              }`}
          >
            Khách sạn ({hotelItems.length})
          </button>
        </div>
      </div>

      {/* Sub Header Action Link */}
      <div className="flex items-center justify-between text-xs text-slate-500 mb-3 px-1">
        <span>
          Hiển thị <strong>{displayedItems.length}</strong> hồ sơ cần thẩm định trong danh sách
        </span>
        <Link
          to={activeTab === "HOTEL" ? "/admin/hotels" : "/admin/partners"}
          className="font-bold text-blue-600 hover:text-blue-800 transition-colors flex items-center gap-1"
        >
          <span>
            {activeTab === "HOTEL"
              ? `Xem toàn bộ Khách sạn (${hotelItems.length})`
              : activeTab === "PARTNER"
                ? `Xem toàn bộ Đối tác (${partnerItems.length})`
                : `Xem toàn bộ thẩm định (${rawItems.length})`}
          </span>
          <span>→</span>
        </Link>
      </div>

      {/* Table Content */}
      <div className="overflow-x-auto">
        <table className="w-full text-left text-xs">
          <thead>
            <tr className="border-b border-slate-100 text-[11px] font-bold text-slate-400 uppercase tracking-wider">
              <th className="pb-3 pl-1 font-semibold">Đơn vị thẩm định</th>
              <th className="pb-3 font-semibold">Khu vực</th>
              <th className="pb-3 font-semibold">Pháp lý &amp; Tiến độ</th>
              <th className="pb-3 pr-1 text-right font-semibold">Thao tác</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {displayedItems.length === 0 ? (
              <tr>
                <td colSpan={4} className="py-8 text-center text-slate-400 text-xs">
                  🎉 Toàn bộ hồ sơ trong mục này đã được thẩm định và xử lý xong!
                </td>
              </tr>
            ) : (
              displayedItems.map((item) => (
                <tr key={`${item.type}_${item.id}`} className="hover:bg-slate-50/60 transition-colors">
                  <td className="py-3 pl-1">
                    <div className="flex items-center gap-2.5">
                      <div
                        className={`w-9 h-9 rounded-xl flex items-center justify-center font-bold text-xs shrink-0 border ${item.type === "HOTEL"
                          ? "bg-amber-50 text-amber-800 border-amber-200"
                          : "bg-blue-50 text-blue-800 border-blue-200"
                          }`}
                      >
                        {item.name.substring(0, 2).toUpperCase()}
                      </div>
                      <div>
                        <div className="flex items-center gap-1.5 flex-wrap">
                          <span className="font-bold text-slate-900 leading-snug">
                            {item.name}
                          </span>
                          <span
                            className={`px-1.5 py-0.2 rounded text-[10px] font-bold border ${item.type === "HOTEL"
                              ? "bg-amber-50 text-amber-700 border-amber-200"
                              : "bg-blue-50 text-blue-700 border-blue-200"
                              }`}
                          >
                            {item.type === "HOTEL" ? "🏨 Khách sạn" : "🏢 Đối tác"}
                          </span>
                        </div>
                        <div className="text-[11px] text-slate-400 mt-0.5">
                          {item.code} • {item.category}
                        </div>
                      </div>
                    </div>
                  </td>

                  <td className="py-3 font-medium text-slate-700">
                    {item.region}
                  </td>

                  <td className="py-3">
                    {item.legalStatus === "valid" ? (
                      <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-[10px] font-bold text-emerald-700 bg-emerald-50 border border-emerald-200/60">
                        <svg className="w-3 h-3" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                          <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2.5" d="M5 13l4 4L19 7" />
                        </svg>
                        Hợp lệ
                      </span>
                    ) : (
                      <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-[10px] font-bold text-amber-700 bg-amber-50 border border-amber-200/60">
                        <svg className="w-3 h-3" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                          <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z" />
                        </svg>
                        {item.legalStatusLabel || "Cần bổ sung"}
                      </span>
                    )}
                  </td>

                  <td className="py-3 pr-1 text-right">
                    <div className="flex items-center justify-end gap-1.5">
                      {item.legalStatus === "valid" ? (
                        <button
                          type="button"
                          disabled={processingId === item.id}
                          onClick={() => handleApprove(item)}
                          className="px-3 py-1.5 bg-blue-600 hover:bg-blue-700 disabled:opacity-60 text-white font-bold text-xs rounded-xl shadow-xs transition-colors cursor-pointer"
                        >
                          {processingId === item.id ? "Đang lưu..." : "Duyệt nhanh"}
                        </button>
                      ) : (
                        <>
                          <button
                            type="button"
                            disabled={processingId === item.id}
                            onClick={() => handleRequestDocs(item)}
                            className="px-2.5 py-1.5 bg-slate-100 hover:bg-slate-200 disabled:opacity-60 text-slate-700 font-bold text-xs rounded-xl transition-colors cursor-pointer"
                          >
                            Bổ sung
                          </button>
                          <button
                            type="button"
                            disabled={processingId === item.id}
                            onClick={() => handleApprove(item)}
                            className="px-2.5 py-1.5 bg-blue-600 hover:bg-blue-700 disabled:opacity-60 text-white font-bold text-xs rounded-xl shadow-xs transition-colors cursor-pointer"
                          >
                            Duyệt
                          </button>
                        </>
                      )}
                      <Link
                        to={
                          item.type === "HOTEL"
                            ? `/admin/hotels?hotelId=${item.id}`
                            : `/admin/partners?appId=${item.id}`
                        }
                        className="px-2.5 py-1.5 bg-slate-50 hover:bg-slate-100 text-slate-700 font-bold text-xs rounded-xl border border-slate-200 transition-colors"
                        title="Xem chi tiết hồ sơ"
                      >
                        Chi tiết
                      </Link>
                      <button
                        type="button"
                        disabled={processingId === item.id}
                        onClick={() => handleDismiss(item)}
                        className="p-1.5 text-slate-400 hover:text-rose-600 rounded-lg hover:bg-rose-50 transition-colors cursor-pointer"
                        title="Từ chối hồ sơ"
                      >
                        ✕
                      </button>
                    </div>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
};

export default PartnerVerificationTable;
