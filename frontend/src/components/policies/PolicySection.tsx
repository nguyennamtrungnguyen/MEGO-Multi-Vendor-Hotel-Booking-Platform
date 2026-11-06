import React from "react";
import type { PolicySectionItem } from "./policyContent";

interface PolicySectionProps {
  section: PolicySectionItem;
}

export const PolicySection: React.FC<PolicySectionProps> = ({ section }) => {
  return (
    <section
      id={section.id}
      className="scroll-mt-24 pt-8 pb-10 border-b border-[#E6E1DA] last:border-b-0"
    >
      {/* Section Header */}
      <div className="flex items-center gap-3 mb-4">
        <h2 className="text-xl sm:text-2xl font-bold text-[#0F223D] tracking-tight group flex items-center gap-2">
          <span>{section.title}</span>
          <a
            href={`#${section.id}`}
            className="text-slate-400 opacity-0 group-hover:opacity-100 transition-opacity duration-150 text-sm hover:text-[#B8935A]"
            aria-label={`Liên kết đến ${section.title}`}
          >
            #
          </a>
        </h2>
        {section.badge && (
          <span className="text-xs bg-[#F9F4EB] text-[#B8935A] font-semibold px-2.5 py-0.5 rounded-full border border-[#E6D5B8]">
            {section.badge}
          </span>
        )}
      </div>

      {/* Main intro text */}
      {section.content && (
        <p className="text-sm sm:text-[15px] leading-relaxed text-slate-700 mb-6">
          {section.content}
        </p>
      )}

      {/* Callout box if any */}
      {section.callout && (
        <div
          className={`p-4 sm:p-5 rounded-2xl mb-6 border text-xs sm:text-sm leading-relaxed ${
            section.callout.type === "warning"
              ? "bg-[#FDF4E7] border-[#F3D5A8] text-[#7A4506]"
              : section.callout.type === "tip"
              ? "bg-[#EBF5F0] border-[#BFE0D2] text-[#134D3A]"
              : "bg-[#EDF2F8] border-[#CAD9EB] text-[#0F223D]"
          }`}
          role="note"
        >
          {section.callout.title && (
            <div className="font-bold mb-1.5 flex items-center gap-2">
              <span className="w-2 h-2 rounded-full bg-current inline-block" />
              <span>{section.callout.title}</span>
            </div>
          )}
          <p>{section.callout.message}</p>
        </div>
      )}

      {/* Visual Table if present */}
      {section.tableData && (
        <div className="my-6 overflow-hidden rounded-2xl border border-[#E6E1DA] shadow-xs bg-white">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs sm:text-sm">
              <thead className="bg-[#FAF8F5] border-b border-[#E6E1DA] text-[#0F223D] font-bold">
                <tr>
                  {section.tableData.headers.map((h, i) => (
                    <th key={i} className="px-4 py-3.5 whitespace-nowrap">
                      {h}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody className="divide-y divide-[#EFECE6] text-slate-700">
                {section.tableData.rows.map((row, rIdx) => (
                  <tr
                    key={rIdx}
                    className="hover:bg-[#F9F4EB]/40 transition-colors duration-150"
                  >
                    {row.map((cell, cIdx) => (
                      <td
                        key={cIdx}
                        className={`px-4 py-3.5 leading-relaxed ${
                          cIdx === 0
                            ? "font-semibold text-[#0F223D]"
                            : cIdx === 1
                            ? "font-medium text-[#1F6F54]"
                            : "text-slate-600"
                        }`}
                      >
                        {cell}
                      </td>
                    ))}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {section.tableData.caption && (
            <div className="bg-[#FAF8F5] px-4 py-2 border-t border-[#E6E1DA] text-[11px] sm:text-xs text-slate-500 italic">
              * {section.tableData.caption}
            </div>
          )}
        </div>
      )}

      {/* Visual Step-by-step Progression if present */}
      {section.steps && section.steps.length > 0 && (
        <div className="my-6 grid grid-cols-1 gap-3.5 sm:gap-4">
          {section.steps.map((st) => (
            <div
              key={st.step}
              className="flex items-start gap-3.5 sm:gap-4 p-4 sm:p-5 rounded-2xl bg-white border border-[#E6E1DA] hover:border-[#B8935A]/50 transition-all shadow-xs"
            >
              <div className="w-8 h-8 sm:w-9 sm:h-9 rounded-xl bg-[#0F223D] text-[#FAF8F5] font-bold text-xs sm:text-sm flex items-center justify-center shrink-0 shadow-xs">
                {st.step}
              </div>
              <div className="flex-1 min-w-0">
                <h3 className="text-sm sm:text-base font-bold text-[#0F223D] mb-1">
                  {st.title}
                </h3>
                <p className="text-xs sm:text-sm text-slate-600 leading-relaxed">
                  {st.description}
                </p>
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Subsections if present */}
      {section.subsections && section.subsections.length > 0 && (
        <div className="space-y-6 mt-6">
          {section.subsections.map((sub) => (
            <div
              key={sub.id}
              id={sub.id}
              className="scroll-mt-28 p-4 sm:p-5 rounded-2xl bg-[#FAF8F5] border border-[#EFECE6]"
            >
              <h3 className="text-base sm:text-lg font-bold text-[#0F223D] mb-2 flex items-center gap-2">
                <span className="w-1.5 h-1.5 rounded-full bg-[#B8935A]" />
                <span>{sub.title}</span>
              </h3>
              <p className="text-xs sm:text-sm text-slate-700 leading-relaxed">
                {sub.content}
              </p>
              {sub.bullets && sub.bullets.length > 0 && (
                <ul className="mt-3 space-y-2 text-xs sm:text-sm text-slate-700 pl-2">
                  {sub.bullets.map((b, bIdx) => (
                    <li key={bIdx} className="flex items-start gap-2.5">
                      <span className="text-[#B8935A] font-bold mt-0.5">•</span>
                      <span className="leading-relaxed">{b}</span>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          ))}
        </div>
      )}

      {/* Standalone bullets if present */}
      {section.bullets && section.bullets.length > 0 && (
        <ul className="mt-4 space-y-2.5 text-xs sm:text-sm text-slate-700 pl-2">
          {section.bullets.map((b, idx) => (
            <li key={idx} className="flex items-start gap-2.5">
              <span className="w-1.5 h-1.5 rounded-full bg-[#B8935A] mt-2 shrink-0" />
              <span className="leading-relaxed">{b}</span>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
};

export default PolicySection;
