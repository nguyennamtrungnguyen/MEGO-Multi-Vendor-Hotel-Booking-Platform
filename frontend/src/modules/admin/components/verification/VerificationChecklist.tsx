import React from "react";

export type ChecklistStatus = "UNCHECKED" | "VALID" | "INVALID";

export interface ChecklistCriterion {
  key: string;
  label: string;
  description?: string;
  required?: boolean;
  tabTarget?: string;
}

interface VerificationChecklistProps {
  title?: string;
  subtitle?: string;
  criteria: ChecklistCriterion[];
  checklistState: Record<string, ChecklistStatus>;
  onUpdateCriterion: (key: string, status: ChecklistStatus) => void;
  onMarkAllValid: () => void;
  onNavigateTab?: (tabKey: string) => void;
  activeTabKey?: string;
  adminNote?: string;
  onAdminNoteChange?: (note: string) => void;
  compact?: boolean;
}

export const VerificationChecklist: React.FC<VerificationChecklistProps> = ({
  title = "Checklist kiểm tra hồ sơ",
  subtitle = "Đánh giá các hạng mục trước khi ra quyết định phê duyệt.",
  criteria,
  checklistState,
  onUpdateCriterion,
  onMarkAllValid,
  onNavigateTab,
  activeTabKey,
  adminNote = "",
  onAdminNoteChange,
}) => {
  const total = criteria.length;
  let validCount = 0;
  let invalidCount = 0;
  let uncheckedCount = 0;

  criteria.forEach((c) => {
    const st = checklistState[c.key] || "UNCHECKED";
    if (st === "VALID") validCount++;
    else if (st === "INVALID") invalidCount++;
    else uncheckedCount++;
  });

  const percent = total > 0 ? Math.round((validCount / total) * 100) : 0;
  const isFullyValid = total > 0 && validCount === total;

  return (
    <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-4 sticky top-6">
      {/* Header */}
      <div className="flex items-center justify-between border-b border-slate-100 pb-3">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="text-sm font-black text-slate-900">{title}</h2>
            {isFullyValid && (
              <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[10px] font-black bg-emerald-100 text-emerald-800">
                Đủ điều kiện duyệt
              </span>
            )}
          </div>
          <p className="text-[11px] text-slate-500 mt-0.5">{subtitle}</p>
        </div>
        <span
          className={`px-2.5 py-1 rounded-full font-black text-xs ${
            isFullyValid
              ? "bg-emerald-50 text-emerald-700"
              : invalidCount > 0
              ? "bg-rose-50 text-rose-700"
              : "bg-blue-50 text-blue-700"
          }`}
        >
          {percent}%
        </span>
      </div>

      {/* Progress Bar */}
      <div>
        <div className="flex items-center justify-between text-[11px] text-slate-500 font-semibold mb-1.5">
          <span>Tiến độ: {validCount}/{total} hợp lệ</span>
          {invalidCount > 0 && (
            <span className="text-rose-600 font-bold">{invalidCount} không hợp lệ</span>
          )}
        </div>
        <div className="w-full h-2 rounded-full bg-slate-100 overflow-hidden flex">
          <div
            className="h-full bg-emerald-500 transition-all duration-300"
            style={{ width: `${(validCount / total) * 100}%` }}
          />
          <div
            className="h-full bg-rose-500 transition-all duration-300"
            style={{ width: `${(invalidCount / total) * 100}%` }}
          />
        </div>
      </div>

      {/* Quick Mark All Button */}
      <div className="flex items-center justify-between pt-1">
        <span className="text-[11px] text-slate-400 font-medium">Thao tác nhanh:</span>
        <button
          type="button"
          onClick={onMarkAllValid}
          className="text-xs font-bold text-blue-600 hover:text-blue-800 hover:underline inline-flex items-center gap-1 cursor-pointer"
        >
          <span>✓</span>
          <span>Đánh dấu tất cả hợp lệ</span>
        </button>
      </div>

      {/* Criteria List */}
      <div className="space-y-2.5">
        {criteria.map((criterion) => {
          const st = checklistState[criterion.key] || "UNCHECKED";
          const isCurrentTab = Boolean(activeTabKey && criterion.tabTarget === activeTabKey);

          const cardStyle = isCurrentTab
            ? st === "VALID"
              ? "bg-emerald-50/90 border-emerald-400 border-l-[5px] border-l-blue-600 ring-2 ring-blue-500/30 shadow-md shadow-blue-500/10 scale-[1.01]"
              : st === "INVALID"
              ? "bg-rose-50/90 border-rose-400 border-l-[5px] border-l-blue-600 ring-2 ring-blue-500/30 shadow-md shadow-blue-500/10 scale-[1.01]"
              : "bg-blue-50/90 border-blue-400 border-l-[5px] border-l-blue-600 ring-2 ring-blue-500/30 shadow-md shadow-blue-500/10 scale-[1.01]"
            : st === "VALID"
            ? "bg-emerald-50/30 border-emerald-200/80 opacity-90 hover:opacity-100"
            : st === "INVALID"
            ? "bg-rose-50/30 border-rose-200/80 opacity-90 hover:opacity-100"
            : "bg-slate-50/60 border-slate-200/80 opacity-90 hover:opacity-100";

          return (
            <div
              key={criterion.key}
              className={`p-3 rounded-xl border transition-all duration-200 ${cardStyle}`}
            >
              <div className="flex items-start justify-between gap-2">
                <div>
                  <div className="text-xs font-bold text-slate-900 flex items-center gap-1.5 flex-wrap">
                    <span className={isCurrentTab ? "text-blue-950 font-black" : ""}>
                      {criterion.label}
                    </span>
                    {criterion.required && (
                      <span className="text-rose-500 text-[10px]" title="Tiêu chí bắt buộc">
                        *
                      </span>
                    )}
                  </div>
                  {criterion.description && (
                    <p
                      className={`text-[11px] mt-0.5 ${
                        isCurrentTab ? "text-slate-600 font-medium" : "text-slate-500"
                      }`}
                    >
                      {criterion.description}
                    </p>
                  )}
                </div>
                {isCurrentTab ? (
                  <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-black bg-blue-600 text-white shadow-xs shrink-0">
                    <span className="w-1.5 h-1.5 rounded-full bg-white animate-pulse" />
                    Đang xem tab
                  </span>
                ) : (
                  criterion.tabTarget && onNavigateTab && (
                    <button
                      type="button"
                      onClick={() => onNavigateTab(criterion.tabTarget!)}
                      className="text-[10px] font-bold text-slate-500 hover:text-blue-600 hover:underline shrink-0 cursor-pointer"
                    >
                      Xem tab →
                    </button>
                  )
                )}
              </div>

              {/* 3 Unified Status Buttons */}
              <div className="flex items-center gap-1.5 mt-2.5 pt-2 border-t border-slate-200/50">
                <button
                  type="button"
                  onClick={() => onUpdateCriterion(criterion.key, "UNCHECKED")}
                  className={`px-2 py-1 rounded-lg text-[10px] font-bold transition-colors cursor-pointer ${
                    st === "UNCHECKED"
                      ? "bg-slate-700 text-white shadow-2xs"
                      : "bg-white text-slate-600 border border-slate-200 hover:bg-slate-100"
                  }`}
                >
                  Chưa kiểm tra
                </button>
                <button
                  type="button"
                  onClick={() => onUpdateCriterion(criterion.key, "VALID")}
                  className={`px-2 py-1 rounded-lg text-[10px] font-bold transition-colors cursor-pointer ${
                    st === "VALID"
                      ? "bg-emerald-600 text-white shadow-2xs"
                      : "bg-white text-emerald-700 border border-emerald-200 hover:bg-emerald-50"
                  }`}
                >
                  ✓ Đã kiểm tra
                </button>
                <button
                  type="button"
                  onClick={() => onUpdateCriterion(criterion.key, "INVALID")}
                  className={`px-2 py-1 rounded-lg text-[10px] font-bold transition-colors cursor-pointer ${
                    st === "INVALID"
                      ? "bg-rose-600 text-white shadow-2xs"
                      : "bg-white text-rose-700 border border-rose-200 hover:bg-rose-50"
                  }`}
                >
                  ✕ Không hợp lệ
                </button>
              </div>
            </div>
          );
        })}
      </div>

      {/* Internal Admin Note */}
      {onAdminNoteChange !== undefined && (
        <div className="pt-2 border-t border-slate-100">
          <label className="block text-xs font-bold text-slate-700 mb-1">
            Ghi chú thẩm định nội bộ
          </label>
          <textarea
            rows={3}
            value={adminNote}
            onChange={(e) => onAdminNoteChange(e.target.value)}
            placeholder="Ghi chú kết quả thẩm định, lỗi phát hiện hoặc lưu ý..."
            className="w-full text-xs p-2.5 rounded-xl border border-slate-200 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500 resize-none bg-slate-50/50"
          />
        </div>
      )}
    </div>
  );
};

export default VerificationChecklist;
