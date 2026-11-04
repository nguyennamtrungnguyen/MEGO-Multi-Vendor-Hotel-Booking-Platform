import React from "react";
import { Link } from "react-router-dom";
import PolicyTableOfContents from "./PolicyTableOfContents";
import type { PolicySectionItem } from "./policyContent";
import { POLICY_NAV_LIST } from "./policyContent";

interface PolicySidebarProps {
  currentSlug: string;
  sections: PolicySectionItem[];
  activeSectionId: string;
  onSelectSection?: (id: string) => void;
}

export const PolicySidebar: React.FC<PolicySidebarProps> = ({
  currentSlug,
  sections,
  activeSectionId,
  onSelectSection,
}) => {
  return (
    <aside className="space-y-6">
      {/* 1. Table of Contents for Current Policy */}
      <PolicyTableOfContents
        sections={sections}
        activeSectionId={activeSectionId}
        onSelectSection={onSelectSection}
      />

      {/* 2. Group Policy Switcher */}
      <div className="bg-white rounded-2xl border border-[#E6E1DA] p-5 shadow-xs">
        <div className="flex items-center gap-2 pb-3 mb-3 border-b border-[#E6E1DA]">
          <span className="w-1.5 h-4 bg-[#0F223D] rounded-full" />
          <h3 className="text-xs font-bold uppercase tracking-wider text-[#0F223D]">
            Chính sách & An tâm
          </h3>
        </div>

        <nav aria-label="Danh mục 5 chính sách MeGo">
          <ul className="space-y-1.5">
            {POLICY_NAV_LIST.map((item) => {
              const isCurrent =
                currentSlug === item.id ||
                (item.id === "refund-policy" && currentSlug === "refund") ||
                (item.id === "booking-terms" && currentSlug === "terms") ||
                (item.id === "payment-security" && currentSlug === "privacy");

              return (
                <li key={item.id}>
                  <Link
                    to={item.path}
                    className={`block px-3 py-2.5 rounded-xl text-xs transition-all duration-150 ${
                      isCurrent
                        ? "bg-[#F9F4EB] text-[#B8935A] font-bold border border-[#E6D5B8]"
                        : "text-slate-600 hover:text-[#0F223D] hover:bg-[#FAF8F5]"
                    }`}
                  >
                    <div className="flex items-center justify-between">
                      <span className="truncate">{item.label}</span>
                      {isCurrent && (
                        <span className="text-[10px] bg-[#B8935A] text-white px-1.5 py-0.5 rounded-full font-medium ml-1">
                          Đang xem
                        </span>
                      )}
                    </div>
                  </Link>
                </li>
              );
            })}
          </ul>
        </nav>
      </div>

      {/* 3. Customer Support Card */}
      <div className="bg-gradient-to-br from-[#0F223D] to-[#1E3A5F] rounded-2xl p-5 text-white shadow-card">
        <div className="flex items-center gap-2 text-xs font-semibold text-[#B8935A] mb-2 uppercase tracking-wider">
          <span className="w-2 h-2 rounded-full bg-emerald-400 animate-pulse" />
          <span>Hỗ trợ trực tuyến 24/7</span>
        </div>
        <h4 className="text-sm font-bold mb-1.5 text-[#FAF8F5]">
          Cần giải đáp về chính sách?
        </h4>
        <p className="text-xs text-slate-300 leading-relaxed mb-4">
          Tổng đài viên MeGo sẵn sàng hướng dẫn thủ tục đặt phòng và hoàn tiền.
        </p>

        <div className="space-y-2 pt-2 border-t border-white/10 text-xs">
          <a
            href="tel:19001234"
            className="flex items-center justify-between py-1.5 px-3 rounded-xl bg-white/10 hover:bg-white/20 transition-colors"
          >
            <span className="text-slate-300">Hotline:</span>
            <span className="font-extrabold text-[#B8935A]">1900 1234</span>
          </a>
          <a
            href="mailto:support@mego.vn"
            className="flex items-center justify-between py-1.5 px-3 rounded-xl bg-white/10 hover:bg-white/20 transition-colors"
          >
            <span className="text-slate-300">Email:</span>
            <span className="font-medium text-white">support@mego.vn</span>
          </a>
        </div>

        <Link
          to="/support"
          className="mt-4 block text-center w-full py-2 rounded-xl bg-[#B8935A] hover:bg-[#96733C] text-[#0F223D] font-bold text-xs transition-colors shadow-xs"
        >
          Trung tâm trợ giúp &rarr;
        </Link>
      </div>
    </aside>
  );
};

export default PolicySidebar;
