import React from "react";

interface VerificationActionBarProps {
  title: string;
  subtitle?: string;
  statusBadge: {
    label: string;
    bg: string;
    dot: string;
  };
  checklistSummary: {
    validCount: number;
    total: number;
  };
  onReject: () => void;
  onRequestRevision: () => void;
  onApprove: () => void;
  approveLabel?: string;
  rejectLabel?: string;
  revisionLabel?: string;
  disabled?: boolean;
}

export const VerificationActionBar: React.FC<VerificationActionBarProps> = ({
  title,
  subtitle,
  statusBadge,
  checklistSummary,
  onReject,
  onRequestRevision,
  onApprove,
  approveLabel = "Phê duyệt",
  rejectLabel = "Từ chối hồ sơ",
  revisionLabel = "Yêu cầu bổ sung hồ sơ",
  disabled = false,
}) => {
  const isAllValid =
    checklistSummary.total > 0 &&
    checklistSummary.validCount === checklistSummary.total;

  return (
    <div className="fixed bottom-0 left-0 right-0 z-40 bg-white/95 backdrop-blur-md border-t border-slate-200/90 shadow-xl py-3 px-4 sm:px-6">
      <div className="max-w-7xl mx-auto flex flex-col sm:flex-row items-center justify-between gap-3">
        {/* Left summary */}
        <div className="flex items-center gap-3 w-full sm:w-auto justify-between sm:justify-start">
          <div className="truncate max-w-[280px] sm:max-w-md">
            <div className="font-extrabold text-sm text-slate-900 truncate">
              {title}
            </div>
            {subtitle && (
              <div className="text-[11px] text-slate-500 truncate">{subtitle}</div>
            )}
          </div>
          <div className="flex items-center gap-2 shrink-0">
            <span
              className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-bold border ${statusBadge.bg}`}
            >
              <span className={`w-1.5 h-1.5 rounded-full ${statusBadge.dot}`} />
              {statusBadge.label}
            </span>
            <span
              className={`px-2 py-0.5 rounded-md text-[11px] font-bold ${
                isAllValid
                  ? "bg-emerald-50 text-emerald-700 border border-emerald-200"
                  : "bg-slate-100 text-slate-700"
              }`}
            >
              Checklist: {checklistSummary.validCount}/{checklistSummary.total} hợp lệ
            </span>
          </div>
        </div>

        {/* Right Action buttons */}
        <div className="flex items-center gap-2 shrink-0 w-full sm:w-auto justify-end">
          <button
            type="button"
            onClick={onReject}
            disabled={disabled}
            className="px-3.5 py-2 rounded-xl text-xs font-bold text-rose-700 bg-rose-50 hover:bg-rose-100 border border-rose-200 transition-colors disabled:opacity-50 cursor-pointer"
          >
            ✕ {rejectLabel}
          </button>
          <button
            type="button"
            onClick={onRequestRevision}
            disabled={disabled}
            className="px-3.5 py-2 rounded-xl text-xs font-bold text-amber-800 bg-amber-50 hover:bg-amber-100 border border-amber-200 transition-colors disabled:opacity-50 cursor-pointer"
          >
            ⚠️ {revisionLabel}
          </button>
          <button
            type="button"
            onClick={onApprove}
            disabled={disabled}
            className="px-4 py-2 rounded-xl text-xs font-bold text-white bg-blue-600 hover:bg-blue-700 shadow-xs transition-colors disabled:opacity-50 flex items-center gap-1.5 cursor-pointer"
          >
            <span>✓</span>
            <span>{approveLabel}</span>
          </button>
        </div>
      </div>
    </div>
  );
};

export default VerificationActionBar;
