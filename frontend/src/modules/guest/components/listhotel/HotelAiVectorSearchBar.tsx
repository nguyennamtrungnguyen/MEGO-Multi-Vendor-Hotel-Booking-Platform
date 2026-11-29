import React, { useState } from "react";
import { Sparkles, Search, X, Loader2 } from "../../../../components/common/Icons";

interface HotelAiVectorSearchBarProps {
  onSearch: (query: string) => void;
  onClear: () => void;
  isLoading: boolean;
  activeQuery: string;
}

const SUGGESTED_PROMPTS = [
  "🏖️ Resort view biển cao cấp lãng mạn",
  "💑 Khách sạn tuần trăng mật cho cặp đôi",
  "👨‍👩‍👧‍👦 Nghỉ dưỡng gia đình có trẻ nhỏ",
  "🏊 Khách sạn có hồ bơi vô cực view đẹp",
  "🐶 Cho phép mang theo thú cưng",
  "💼 Khách sạn trung tâm tiện công tác",
];

export const HotelAiVectorSearchBar: React.FC<HotelAiVectorSearchBarProps> = ({
  onSearch,
  onClear,
  isLoading,
  activeQuery,
}) => {
  const [inputVal, setInputVal] = useState(activeQuery);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (inputVal.trim()) {
      onSearch(inputVal.trim());
    }
  };

  const handleSelectPrompt = (prompt: string) => {
    const cleanPrompt = prompt.replace(/^[\p{Emoji}\s]+/u, "").trim();
    setInputVal(cleanPrompt);
    onSearch(cleanPrompt);
  };

  const handleClear = () => {
    setInputVal("");
    onClear();
  };

  return (
    <div className="relative overflow-hidden rounded-2xl bg-gradient-to-r from-[#1677FF] via-blue-600 to-indigo-600 p-[1.5px] shadow-sm mb-4">
      <div
        className="rounded-[15px] bg-white p-4 sm:p-5 transition-colors duration-200"
        style={{ backgroundColor: "var(--card-bg, #FFFFFF)" }}
      >
        {/* Header Title with Friendly MeGo AI Branding */}
        <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
          <div className="flex items-center gap-2.5">
            <img
              src="/assets/mego-ai.png"
              onError={(e) => {
                e.currentTarget.src = "/mego-ai.png";
              }}
              alt="MeGo AI"
              className="h-9 w-9 rounded-xl object-cover ring-2 ring-blue-500/20 shadow-sm"
            />
            <div>
              <div className="flex flex-wrap items-center gap-2">
                <h3 className="text-sm sm:text-base font-bold text-slate-900">
                  Tìm kiếm thông minh với MeGo AI
                </h3>
                <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[10px] font-bold bg-blue-50 text-[#1677FF] border border-blue-200">
                  <Sparkles className="w-3 h-3 text-amber-500" />
                  Trợ lý gợi ý kỳ nghỉ
                </span>
              </div>
              <p className="text-xs text-slate-500 mt-0.5">
                Mô tả kỳ nghỉ mong muốn bằng ngôn ngữ tự nhiên — MeGo AI sẽ chọn lọc những khách sạn và resort phù hợp nhất cho bạn
              </p>
            </div>
          </div>

          {activeQuery && (
            <button
              type="button"
              onClick={handleClear}
              className="inline-flex items-center gap-1 text-xs text-rose-600 hover:text-rose-700 font-semibold px-2.5 py-1 rounded-lg bg-rose-50 hover:bg-rose-100 transition-colors cursor-pointer"
            >
              <X className="w-3.5 h-3.5" />
              Quay lại danh sách thường
            </button>
          )}
        </div>

        {/* Input Form */}
        <form onSubmit={handleSubmit} className="flex gap-2">
          <div className="relative flex-1">
            <input
              type="text"
              value={inputVal}
              onChange={(e) => setInputVal(e.target.value)}
              placeholder="Bạn đang tìm kỳ nghỉ như thế nào? (VD: Resort yên tĩnh gần biển Đà Nẵng có hồ bơi cho gia đình...)"
              className="w-full rounded-xl border border-slate-200 bg-slate-50/70 px-4 py-2.5 sm:py-3 pl-10 text-sm text-slate-900 placeholder-slate-400 focus:border-[#1677FF] focus:bg-white focus:outline-none focus:ring-2 focus:ring-blue-100 transition-all"
            />
            <Search className="absolute left-3.5 top-1/2 -translate-y-1/2 h-4 w-4 text-slate-400" />
            {inputVal && (
              <button
                type="button"
                onClick={() => setInputVal("")}
                className="absolute right-3 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600 p-1"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            )}
          </div>

          <button
            type="submit"
            disabled={isLoading || !inputVal.trim()}
            className="inline-flex items-center justify-center gap-1.5 rounded-xl bg-gradient-to-r from-[#1677FF] to-blue-600 px-4 sm:px-6 py-2.5 text-xs sm:text-sm font-semibold text-white shadow-sm hover:from-blue-600 hover:to-blue-700 disabled:opacity-50 transition-all shrink-0 cursor-pointer"
          >
            {isLoading ? (
              <>
                <Loader2 className="w-4 h-4 animate-spin" />
                <span>MeGo AI đang tìm...</span>
              </>
            ) : (
              <>
                <Sparkles className="w-4 h-4 text-amber-300" />
                <span>Khám phá với MeGo AI</span>
              </>
            )}
          </button>
        </form>

        {/* Suggested Prompts Pills */}
        <div className="mt-3 flex flex-wrap items-center gap-1.5 pt-2 border-t border-slate-100">
          <span className="text-[11px] font-semibold text-slate-500 mr-1 flex items-center gap-1">
            <Sparkles className="w-3 h-3 text-[#1677FF]" /> Gợi ý nhanh:
          </span>
          {SUGGESTED_PROMPTS.map((prompt, idx) => (
            <button
              key={idx}
              type="button"
              onClick={() => handleSelectPrompt(prompt)}
              className="inline-flex items-center rounded-lg border border-slate-200 bg-slate-50/90 px-2.5 py-1 text-[11px] font-medium text-slate-600 hover:border-blue-300 hover:bg-blue-50 hover:text-[#1677FF] transition-colors cursor-pointer"
            >
              {prompt}
            </button>
          ))}
        </div>
      </div>
    </div>
  );
};
