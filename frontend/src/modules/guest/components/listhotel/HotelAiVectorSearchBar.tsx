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
    // Bỏ emoji ở đầu nếu có
    const cleanPrompt = prompt.replace(/^[\p{Emoji}\s]+/u, "").trim();
    setInputVal(cleanPrompt);
    onSearch(cleanPrompt);
  };

  const handleClear = () => {
    setInputVal("");
    onClear();
  };

  return (
    <div className="relative overflow-hidden rounded-2xl bg-gradient-to-r from-blue-600 via-indigo-600 to-violet-600 p-[1px] shadow-sm mb-4">
      <div className="rounded-[15px] bg-white p-4 sm:p-5">
        {/* Header Title with AI Badges */}
        <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
          <div className="flex items-center gap-2">
            <img
              src="/assets/mego-ai.png"
              onError={(e) => {
                e.currentTarget.src = "/mego-ai.png";
              }}
              alt="MEGO AI"
              className="h-8 w-8 rounded-xl object-cover ring-2 ring-indigo-500/20 shadow-sm"
            />
            <div>
              <div className="flex items-center gap-2">
                <h3 className="text-sm sm:text-base font-bold text-slate-900">
                  Tìm kiếm thông minh AI (Vector Search)
                </h3>
                <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[10px] font-bold bg-indigo-50 text-indigo-600 border border-indigo-200">
                  Google Gemini + MariaDB
                </span>
              </div>
              <p className="text-xs text-slate-500 mt-0.5">
                Hiểu ngữ nghĩa tự nhiên của bạn: tìm theo phong cách, không gian nghỉ dưỡng, tiện ích đặc biệt...
              </p>
            </div>
          </div>

          {activeQuery && (
            <button
              type="button"
              onClick={handleClear}
              className="inline-flex items-center gap-1 text-xs text-rose-600 hover:text-rose-700 font-semibold px-2.5 py-1 rounded-lg bg-rose-50 hover:bg-rose-100 transition-colors"
            >
              <X className="w-3.5 h-3.5" />
              Tắt tìm kiếm AI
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
              placeholder="VD: Resort yên tĩnh view biển Đà Nẵng có hồ bơi riêng cho tuần trăng mật..."
              className="w-full rounded-xl border border-slate-200 bg-slate-50/70 px-4 py-2.5 sm:py-3 pl-10 text-sm text-slate-900 placeholder-slate-400 focus:border-indigo-500 focus:bg-white focus:outline-none focus:ring-2 focus:ring-indigo-100 transition-all"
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
            className="inline-flex items-center justify-center gap-1.5 rounded-xl bg-gradient-to-r from-blue-600 to-indigo-600 px-4 sm:px-6 py-2.5 text-xs sm:text-sm font-semibold text-white shadow-sm hover:from-blue-700 hover:to-indigo-700 disabled:opacity-50 transition-all shrink-0 cursor-pointer"
          >
            {isLoading ? (
              <>
                <Loader2 className="w-4 h-4 animate-spin" />
                <span>Đang quét vector...</span>
              </>
            ) : (
              <>
                <Sparkles className="w-4 h-4 text-amber-300" />
                <span>Tìm bằng AI</span>
              </>
            )}
          </button>
        </form>

        {/* Suggested Prompts Pills */}
        <div className="mt-3 flex flex-wrap items-center gap-1.5 pt-1 border-t border-slate-100">
          <span className="text-[11px] font-semibold text-slate-500 mr-1 flex items-center gap-1">
            <Sparkles className="w-3 h-3 text-indigo-500" /> Gợi ý tìm:
          </span>
          {SUGGESTED_PROMPTS.map((prompt, idx) => (
            <button
              key={idx}
              type="button"
              onClick={() => handleSelectPrompt(prompt)}
              className="inline-flex items-center rounded-lg border border-slate-200 bg-slate-50/90 px-2.5 py-1 text-[11px] font-medium text-slate-600 hover:border-indigo-300 hover:bg-indigo-50 hover:text-indigo-700 transition-colors"
            >
              {prompt}
            </button>
          ))}
        </div>
      </div>
    </div>
  );
};
