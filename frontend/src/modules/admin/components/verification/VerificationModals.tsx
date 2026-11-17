import React, { useState } from "react";

// ── Approve Modal ──────────────────────────────────────────────────────────

interface ApproveModalProps {
  isOpen: boolean;
  onClose: () => void;
  onConfirm: (note: string) => Promise<void> | void;
  title: string;
  targetName: string;
  submitting?: boolean;
}

export const ApproveModal: React.FC<ApproveModalProps> = ({
  isOpen,
  onClose,
  onConfirm,
  title,
  targetName,
  submitting = false,
}) => {
  const [note, setNote] = useState("");

  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/60 backdrop-blur-xs animate-in fade-in duration-200">
      <div className="bg-white w-full max-w-lg rounded-3xl shadow-2xl border border-slate-200 overflow-hidden animate-in zoom-in-95 duration-150">
        <div className="p-6 pb-4 border-b border-slate-100 flex items-start gap-4">
          <div className="w-12 h-12 rounded-2xl bg-emerald-100 text-emerald-600 flex items-center justify-center shrink-0">
            <svg className="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M5 13l4 4L19 7" />
            </svg>
          </div>
          <div>
            <h3 className="text-lg font-bold text-slate-900">{title}</h3>
            <p className="text-xs text-slate-500 mt-1">
              Bạn đang chuẩn bị phê duyệt cho hồ sơ:{" "}
              <strong className="text-slate-900">{targetName}</strong>.
            </p>
          </div>
        </div>

        <div className="p-6 space-y-4">
          <div className="p-3.5 rounded-2xl bg-emerald-50/60 border border-emerald-100 text-xs text-emerald-800 space-y-1">
            <div className="font-bold flex items-center gap-1.5">
              <span>✓ Quyền hạn sau khi phê duyệt:</span>
            </div>
            <p className="text-emerald-700">
              Đối tác sẽ được kích hoạt quyền quản lý, thiết lập phòng và nhận đơn đặt trên MeGo.
            </p>
          </div>

          <div>
            <label className="block text-xs font-bold text-slate-700 mb-1.5">
              Ghi chú phê duyệt (Tùy chọn)
            </label>
            <textarea
              rows={3}
              value={note}
              onChange={(e) => setNote(e.target.value)}
              placeholder="Hồ sơ hợp lệ, đã xác minh đầy đủ thông tin pháp lý..."
              className="w-full text-xs p-3 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 focus:ring-emerald-500/20 focus:border-emerald-500 resize-none bg-slate-50/50"
            />
          </div>
        </div>

        <div className="p-4 bg-slate-50 border-t border-slate-100 flex items-center justify-end gap-2.5">
          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            className="px-4 py-2 text-xs font-bold text-slate-600 hover:bg-slate-200/70 rounded-xl transition-colors cursor-pointer"
          >
            Hủy bỏ
          </button>
          <button
            type="button"
            onClick={() => onConfirm(note)}
            disabled={submitting}
            className="px-5 py-2 text-xs font-bold text-white bg-emerald-600 hover:bg-emerald-700 rounded-xl shadow-xs transition-colors flex items-center gap-2 cursor-pointer"
          >
            {submitting && (
              <span className="w-3.5 h-3.5 border-2 border-white/30 border-t-white rounded-full animate-spin" />
            )}
            <span>Xác nhận Phê duyệt</span>
          </button>
        </div>
      </div>
    </div>
  );
};

// ── Needs Revision Modal ───────────────────────────────────────────────────

interface NeedsRevisionModalProps {
  isOpen: boolean;
  onClose: () => void;
  onConfirm: (reason: string, missingItems: string[]) => Promise<void> | void;
  title: string;
  targetName: string;
  suggestedChecklist?: string[];
  submitting?: boolean;
}

export const NeedsRevisionModal: React.FC<NeedsRevisionModalProps> = ({
  isOpen,
  onClose,
  onConfirm,
  title,
  targetName,
  suggestedChecklist = [],
  submitting = false,
}) => {
  const [reason, setReason] = useState("");
  const [selectedItems, setSelectedItems] = useState<string[]>([]);

  if (!isOpen) return null;

  const toggleItem = (item: string) => {
    setSelectedItems((prev) =>
      prev.includes(item) ? prev.filter((i) => i !== item) : [...prev, item]
    );
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/60 backdrop-blur-xs animate-in fade-in duration-200">
      <div className="bg-white w-full max-w-lg rounded-3xl shadow-2xl border border-slate-200 overflow-hidden animate-in zoom-in-95 duration-150">
        <div className="p-6 pb-4 border-b border-slate-100 flex items-start gap-4">
          <div className="w-12 h-12 rounded-2xl bg-amber-100 text-amber-700 flex items-center justify-center shrink-0">
            <svg className="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z" />
            </svg>
          </div>
          <div>
            <h3 className="text-lg font-bold text-slate-900">{title}</h3>
            <p className="text-xs text-slate-500 mt-1">
              Gửi yêu cầu chỉnh sửa hoặc bổ sung tài liệu cho:{" "}
              <strong className="text-slate-900">{targetName}</strong>.
            </p>
          </div>
        </div>

        <div className="p-6 space-y-4 max-h-[70vh] overflow-y-auto">
          {suggestedChecklist.length > 0 && (
            <div>
              <label className="block text-xs font-bold text-slate-700 mb-2">
                Hạng mục cần yêu cầu bổ sung / sửa đổi:
              </label>
              <div className="space-y-1.5">
                {suggestedChecklist.map((item) => (
                  <label
                    key={item}
                    className="flex items-center gap-2 p-2 rounded-xl border border-slate-200/80 bg-slate-50/60 hover:bg-amber-50/50 cursor-pointer text-xs"
                  >
                    <input
                      type="checkbox"
                      checked={selectedItems.includes(item)}
                      onChange={() => toggleItem(item)}
                      className="rounded text-amber-600 focus:ring-amber-500"
                    />
                    <span className="font-semibold text-slate-800">{item}</span>
                  </label>
                ))}
              </div>
            </div>
          )}

          <div>
            <label className="block text-xs font-bold text-slate-700 mb-1.5">
              Chi tiết hướng dẫn bổ sung (Bắt buộc) <span className="text-rose-500">*</span>
            </label>
            <textarea
              rows={4}
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="Vui lòng nêu rõ tài liệu nào bị mờ, thông tin nào chưa trùng khớp để đối tác chỉnh sửa nhanh chóng..."
              className="w-full text-xs p-3 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 focus:ring-amber-500/20 focus:border-amber-500 resize-none bg-slate-50/50"
            />
          </div>
        </div>

        <div className="p-4 bg-slate-50 border-t border-slate-100 flex items-center justify-end gap-2.5">
          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            className="px-4 py-2 text-xs font-bold text-slate-600 hover:bg-slate-200/70 rounded-xl transition-colors cursor-pointer"
          >
            Hủy bỏ
          </button>
          <button
            type="button"
            onClick={() => onConfirm(reason, selectedItems)}
            disabled={submitting || !reason.trim()}
            className="px-5 py-2 text-xs font-bold text-white bg-amber-600 hover:bg-amber-700 rounded-xl shadow-xs transition-colors flex items-center gap-2 disabled:opacity-50 cursor-pointer"
          >
            {submitting && (
              <span className="w-3.5 h-3.5 border-2 border-white/30 border-t-white rounded-full animate-spin" />
            )}
            <span>Gửi yêu cầu bổ sung</span>
          </button>
        </div>
      </div>
    </div>
  );
};

// ── Reject Modal ───────────────────────────────────────────────────────────

interface RejectModalProps {
  isOpen: boolean;
  onClose: () => void;
  onConfirm: (reason: string) => Promise<void> | void;
  title: string;
  targetName: string;
  submitting?: boolean;
}

export const RejectModal: React.FC<RejectModalProps> = ({
  isOpen,
  onClose,
  onConfirm,
  title,
  targetName,
  submitting = false,
}) => {
  const [reason, setReason] = useState("");

  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/60 backdrop-blur-xs animate-in fade-in duration-200">
      <div className="bg-white w-full max-w-lg rounded-3xl shadow-2xl border border-slate-200 overflow-hidden animate-in zoom-in-95 duration-150">
        <div className="p-6 pb-4 border-b border-slate-100 flex items-start gap-4">
          <div className="w-12 h-12 rounded-2xl bg-rose-100 text-rose-600 flex items-center justify-center shrink-0">
            <svg className="w-6 h-6" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M6 18L18 6M6 6l12 12" />
            </svg>
          </div>
          <div>
            <h3 className="text-lg font-bold text-slate-900">{title}</h3>
            <p className="text-xs text-slate-500 mt-1">
              Từ chối hồ sơ: <strong className="text-slate-900">{targetName}</strong>.
            </p>
          </div>
        </div>

        <div className="p-6 space-y-4">
          <div className="p-3.5 rounded-2xl bg-rose-50/60 border border-rose-100 text-xs text-rose-800 space-y-1">
            <div className="font-bold flex items-center gap-1.5">
              <span>⚠️ Cảnh báo hành động:</span>
            </div>
            <p className="text-rose-700">
              Hồ sơ sau khi bị từ chối sẽ chuyển trạng thái REJECTED. Đối tác sẽ nhận được lý do từ chối cụ thể.
            </p>
          </div>

          <div>
            <label className="block text-xs font-bold text-slate-700 mb-1.5">
              Lý do từ chối hồ sơ (Bắt buộc) <span className="text-rose-500">*</span>
            </label>
            <textarea
              rows={4}
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder="Hồ sơ giả mạo, giấy phép kinh doanh hết hạn hoặc không đáp ứng điều kiện vận hành trên MeGo..."
              className="w-full text-xs p-3 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 focus:ring-rose-500/20 focus:border-rose-500 resize-none bg-slate-50/50"
            />
          </div>
        </div>

        <div className="p-4 bg-slate-50 border-t border-slate-100 flex items-center justify-end gap-2.5">
          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            className="px-4 py-2 text-xs font-bold text-slate-600 hover:bg-slate-200/70 rounded-xl transition-colors cursor-pointer"
          >
            Hủy bỏ
          </button>
          <button
            type="button"
            onClick={() => onConfirm(reason)}
            disabled={submitting || !reason.trim()}
            className="px-5 py-2 text-xs font-bold text-white bg-rose-600 hover:bg-rose-700 rounded-xl shadow-xs transition-colors flex items-center gap-2 disabled:opacity-50 cursor-pointer"
          >
            {submitting && (
              <span className="w-3.5 h-3.5 border-2 border-white/30 border-t-white rounded-full animate-spin" />
            )}
            <span>Xác nhận Từ chối</span>
          </button>
        </div>
      </div>
    </div>
  );
};

// ── Document Preview Modal ─────────────────────────────────────────────────

interface DocumentPreviewModalProps {
  isOpen: boolean;
  onClose: () => void;
  title: string;
  fileUrl: string;
  fileFormat?: string;
  status?: string;
}

export const DocumentPreviewModal: React.FC<DocumentPreviewModalProps> = ({
  isOpen,
  onClose,
  title,
  fileUrl,
  fileFormat = "JPG",
  status,
}) => {
  const [zoom, setZoom] = useState(1);
  const [rotate, setRotate] = useState(0);

  if (!isOpen) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/80 backdrop-blur-sm animate-in fade-in duration-200">
      <div className="bg-white w-full max-w-4xl max-h-[92vh] rounded-3xl shadow-2xl border border-slate-200 flex flex-col overflow-hidden">
        {/* Header */}
        <div className="p-4 px-6 border-b border-slate-100 flex items-center justify-between gap-4 bg-slate-50/70">
          <div className="flex items-center gap-3">
            <span className="px-2 py-0.5 rounded bg-blue-100 text-blue-700 font-mono font-bold text-[11px]">
              {fileFormat}
            </span>
            <h3 className="text-sm font-bold text-slate-900 truncate max-w-md">{title}</h3>
            {status && (
              <span className="text-[11px] font-bold text-slate-500">({status})</span>
            )}
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => setZoom((z) => Math.max(0.6, z - 0.2))}
              className="p-1.5 rounded-lg border border-slate-200 hover:bg-slate-100 text-slate-700 text-xs font-bold"
              title="Thu nhỏ"
            >
              🔍-
            </button>
            <span className="text-xs font-mono font-bold text-slate-500 w-12 text-center">
              {Math.round(zoom * 100)}%
            </span>
            <button
              type="button"
              onClick={() => setZoom((z) => Math.min(2.5, z + 0.2))}
              className="p-1.5 rounded-lg border border-slate-200 hover:bg-slate-100 text-slate-700 text-xs font-bold"
              title="Phóng to"
            >
              🔍+
            </button>
            <button
              type="button"
              onClick={() => setRotate((r) => (r + 90) % 360)}
              className="p-1.5 rounded-lg border border-slate-200 hover:bg-slate-100 text-slate-700 text-xs font-bold"
              title="Xoay 90 độ"
            >
              ↻ Xoay
            </button>
            <button
              type="button"
              onClick={onClose}
              className="w-8 h-8 rounded-full bg-slate-200 hover:bg-slate-300 text-slate-700 flex items-center justify-center font-bold text-sm ml-2 cursor-pointer"
            >
              ✕
            </button>
          </div>
        </div>

        {/* Viewer */}
        <div className="flex-1 p-6 overflow-auto flex items-center justify-center bg-slate-900/5">
          <img
            src={fileUrl}
            alt={title}
            style={{
              transform: `scale(${zoom}) rotate(${rotate}deg)`,
              transition: "transform 0.2s ease",
            }}
            className="max-h-[65vh] max-w-full object-contain rounded-xl shadow-md"
            onError={(e) => {
              (e.target as HTMLImageElement).src =
                "https://images.unsplash.com/photo-1554224155-8d04cb21cd6c?w=1000&auto=format&fit=crop&q=80";
            }}
          />
        </div>

        {/* Footer */}
        <div className="p-3 px-6 bg-slate-50 border-t border-slate-100 flex items-center justify-between text-xs text-slate-500">
          <span>Kéo cuộn chuột hoặc dùng các nút điều khiển để phóng to / thu nhỏ tài liệu</span>
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-1.5 bg-slate-200 hover:bg-slate-300 font-bold text-slate-700 rounded-lg cursor-pointer"
          >
            Đóng xem thử
          </button>
        </div>
      </div>
    </div>
  );
};
