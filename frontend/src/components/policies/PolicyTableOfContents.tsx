import React, { useState } from "react";
import type { PolicySectionItem } from "./policyContent";

interface PolicyTableOfContentsProps {
  sections: PolicySectionItem[];
  activeSectionId: string;
  onSelectSection?: (id: string) => void;
}

export const PolicyTableOfContents: React.FC<PolicyTableOfContentsProps> = ({
  sections,
  activeSectionId,
  onSelectSection,
}) => {
  const [isOpenMobile, setIsOpenMobile] = useState(false);

  const scrollToId = (id: string, e: React.MouseEvent) => {
    e.preventDefault();
    setIsOpenMobile(false);
    const element = document.getElementById(id);
    if (element) {
      const yOffset = -90; // offset for sticky header
      const y =
        element.getBoundingClientRect().top + window.pageYOffset + yOffset;
      window.scrollTo({ top: y, behavior: "smooth" });
      window.history.replaceState(null, "", `#${id}`);
      if (onSelectSection) onSelectSection(id);
    }
  };

  const activeTitle =
    sections.find((s) => s.id === activeSectionId)?.title || "Mục lục chính sách";

  return (
    <>
      {/* Mobile Sticky Bar */}
      <div className="lg:hidden mb-6 sticky top-16 z-20">
        <div className="bg-white/95 backdrop-blur-md border border-[#E6E1DA] rounded-2xl shadow-xs overflow-hidden">
          <button
            type="button"
            onClick={() => setIsOpenMobile(!isOpenMobile)}
            className="w-full px-4 py-3 text-left flex items-center justify-between text-xs sm:text-sm font-semibold text-[#0F223D]"
            aria-expanded={isOpenMobile}
          >
            <div className="flex items-center gap-2 truncate">
              <span className="text-[#B8935A]">☰</span>
              <span className="text-slate-500 font-normal">Mục lục:</span>
              <span className="truncate text-[#0F223D] font-bold">
                {activeTitle}
              </span>
            </div>
            <span
              className={`transform transition-transform text-slate-400 ${
                isOpenMobile ? "rotate-180" : ""
              }`}
            >
              ▼
            </span>
          </button>

          {isOpenMobile && (
            <div className="border-t border-[#E6E1DA] p-3 max-h-72 overflow-y-auto space-y-1 bg-[#FAF8F5]">
              {sections.map((section) => {
                const isActive = activeSectionId === section.id;
                return (
                  <a
                    key={section.id}
                    href={`#${section.id}`}
                    onClick={(e) => scrollToId(section.id, e)}
                    className={`block px-3 py-2 rounded-xl text-xs transition-colors duration-150 ${
                      isActive
                        ? "bg-[#0F223D] text-white font-semibold"
                        : "text-slate-700 hover:bg-white hover:text-[#0F223D]"
                    }`}
                  >
                    {section.title}
                  </a>
                );
              })}
            </div>
          )}
        </div>
      </div>

      {/* Desktop Sticky Sidebar TOC */}
      <nav
        aria-label="Mục lục bài viết"
        className="hidden lg:block bg-white rounded-2xl border border-[#E6E1DA] p-5 shadow-xs"
      >
        <div className="flex items-center gap-2 pb-3 mb-3 border-b border-[#E6E1DA]">
          <span className="w-1.5 h-4 bg-[#B8935A] rounded-full" />
          <h3 className="text-xs font-bold uppercase tracking-wider text-[#0F223D]">
            Mục lục nội dung
          </h3>
        </div>

        <ul className="space-y-1 text-xs">
          {sections.map((section) => {
            const isActive = activeSectionId === section.id;
            return (
              <li key={section.id}>
                <a
                  href={`#${section.id}`}
                  onClick={(e) => scrollToId(section.id, e)}
                  className={`group flex items-start gap-2.5 px-3 py-2 rounded-xl transition-all duration-150 leading-relaxed ${
                    isActive
                      ? "bg-[#0F223D] text-white font-semibold shadow-xs"
                      : "text-slate-600 hover:text-[#0F223D] hover:bg-[#FAF8F5]"
                  }`}
                >
                  <span
                    className={`mt-1.5 w-1.5 h-1.5 rounded-full shrink-0 transition-colors ${
                      isActive
                        ? "bg-[#B8935A]"
                        : "bg-slate-300 group-hover:bg-[#B8935A]"
                    }`}
                  />
                  <span className="flex-1">{section.title}</span>
                </a>
              </li>
            );
          })}
        </ul>
      </nav>
    </>
  );
};

export default PolicyTableOfContents;
