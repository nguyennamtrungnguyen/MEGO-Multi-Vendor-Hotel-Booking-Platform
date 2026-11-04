import React, { useState, useEffect } from "react";
import { Link } from "react-router-dom";
import type { PolicyDocument } from "./policyContent";
import { POLICY_NAV_LIST } from "./policyContent";
import PolicySidebar from "./PolicySidebar";
import PolicySection from "./PolicySection";

interface PolicyLayoutProps {
  policy: PolicyDocument;
}

export const PolicyLayout: React.FC<PolicyLayoutProps> = ({ policy }) => {
  const [activeSectionId, setActiveSectionId] = useState<string>(
    policy.sections[0]?.id || ""
  );
  const [showScrollTop, setShowScrollTop] = useState<boolean>(false);
  const [copiedLink, setCopiedLink] = useState<boolean>(false);

  // Set page title & meta description for SEO
  useEffect(() => {
    document.title = policy.metaTitle || `${policy.title} | MeGo`;
    let metaDesc = document.querySelector('meta[name="description"]');
    if (!metaDesc) {
      metaDesc = document.createElement("meta");
      metaDesc.setAttribute("name", "description");
      document.head.appendChild(metaDesc);
    }
    metaDesc.setAttribute("content", policy.metaDescription || policy.summary);

    // Scroll to top or to hash if present in URL
    const hash = window.location.hash.replace("#", "");
    if (hash) {
      setTimeout(() => {
        const el = document.getElementById(hash);
        if (el) {
          const y = el.getBoundingClientRect().top + window.pageYOffset - 90;
          window.scrollTo({ top: y, behavior: "smooth" });
          setActiveSectionId(hash);
        }
      }, 100);
    } else {
      window.scrollTo({ top: 0, behavior: "smooth" });
      setTimeout(() => {
        if (policy.sections[0]) {
          setActiveSectionId(policy.sections[0].id);
        }
      }, 0);
    }
  }, [policy]);

  // Monitor scroll for back-to-top button & active section highlight
  useEffect(() => {
    const handleScroll = () => {
      // Toggle back-to-top button visibility
      if (window.scrollY > 350) {
        setShowScrollTop(true);
      } else {
        setShowScrollTop(false);
      }

      // Detect active section using heading offsets
      const sectionElements = policy.sections
        .map((s) => ({
          id: s.id,
          element: document.getElementById(s.id),
        }))
        .filter((s): s is { id: string; element: HTMLElement } => s.element !== null);

      const scrollPosition = window.scrollY + 120; // header offset

      for (let i = sectionElements.length - 1; i >= 0; i--) {
        const item = sectionElements[i];
        if (item.element.offsetTop <= scrollPosition) {
          setActiveSectionId(item.id);
          break;
        }
      }
    };

    window.addEventListener("scroll", handleScroll, { passive: true });
    return () => window.removeEventListener("scroll", handleScroll);
  }, [policy]);

  const scrollToTop = () => {
    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  const handleCopyLink = () => {
    navigator.clipboard.writeText(window.location.href);
    setCopiedLink(true);
    setTimeout(() => setCopiedLink(false), 2000);
  };

  // Find previous and next policies in the 5 main policies list
  const currentIndex = POLICY_NAV_LIST.findIndex((p) => p.id === policy.id);
  const prevPolicy = currentIndex > 0 ? POLICY_NAV_LIST[currentIndex - 1] : null;
  const nextPolicy =
    currentIndex >= 0 && currentIndex < POLICY_NAV_LIST.length - 1
      ? POLICY_NAV_LIST[currentIndex + 1]
      : null;

  return (
    <div className="min-h-screen bg-[#FAF8F5] py-6 sm:py-10 text-slate-800">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        {/* Breadcrumb Navigation */}
        <nav aria-label="Đường dẫn trang" className="mb-5">
          <ol className="flex items-center space-x-2 text-xs sm:text-sm text-slate-500">
            <li>
              <Link
                to="/"
                className="hover:text-[#0F223D] transition-colors font-medium"
              >
                Trang chủ
              </Link>
            </li>
            <li className="text-slate-400">/</li>
            <li>
              <span className="text-slate-500 font-medium">Chính sách & An tâm</span>
            </li>
            <li className="text-slate-400">/</li>
            <li className="text-[#0F223D] font-semibold truncate max-w-[200px] sm:max-w-none">
              {policy.title}
            </li>
          </ol>
        </nav>

        

        {/* Top Policy Quick Navigation Pills */}
        <div className="mb-8 overflow-x-auto pb-2 scrollbar-none">
          <div className="flex items-center gap-2 min-w-max">
            {POLICY_NAV_LIST.map((nav) => {
              const isCurrent =
                nav.id === policy.id ||
                (nav.id === "refund-policy" && policy.id === "refund") ||
                (nav.id === "booking-terms" && policy.id === "terms") ||
                (nav.id === "payment-security" && policy.id === "privacy");

              return (
                <Link
                  key={nav.id}
                  to={nav.path}
                  className={`px-4 py-2 rounded-2xl text-xs sm:text-sm font-semibold transition-all whitespace-nowrap shadow-xs ${
                    isCurrent
                      ? "bg-[#0F223D] text-white"
                      : "bg-white text-slate-700 hover:text-[#0F223D] hover:bg-[#FAF8F5] border border-[#E6E1DA]"
                  }`}
                >
                  {nav.shortLabel}
                </Link>
              );
            })}
          </div>
        </div>

        {/* Main Content Layout (Sidebar + Document Body) */}
        <div className="grid grid-cols-1 lg:grid-cols-[290px_1fr] gap-8 items-start">
          {/* Left Column: Sticky Sidebar & TOC */}
          <div className="lg:sticky lg:top-20 z-10">
            <PolicySidebar
              currentSlug={policy.id}
              sections={policy.sections}
              activeSectionId={activeSectionId}
              onSelectSection={(id) => setActiveSectionId(id)}
            />
          </div>

          {/* Right Column: Detailed Content Body */}
          <main className="bg-white rounded-3xl border border-[#E6E1DA] p-6 sm:p-10 shadow-xs min-w-0">
            {/* Document Header */}
            <div className="pb-8 border-b border-[#E6E1DA]">
              <div className="flex flex-wrap items-center justify-between gap-3 mb-4">
                <div className="flex items-center gap-2">
                  <span className="text-xs bg-[#F9F4EB] text-[#B8935A] font-bold px-3 py-1 rounded-full border border-[#E6D5B8]">
                    {policy.category}
                  </span>
                </div>

                <button
                  type="button"
                  onClick={handleCopyLink}
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border border-[#E6E1DA] hover:border-[#B8935A] hover:bg-[#FAF8F5] text-xs font-semibold text-slate-700 transition-colors"
                  title="Sao chép liên kết chính sách này"
                >
                  <span>{copiedLink ? "✓ Đã sao chép" : "🔗 Sao chép liên kết"}</span>
                </button>
              </div>

              <h1 className="text-2xl sm:text-3xl lg:text-4xl font-extrabold text-[#0F223D] tracking-tight mb-4">
                {policy.title}
              </h1>

              <p className="text-sm sm:text-base text-slate-600 leading-relaxed mb-6 font-normal">
                {policy.summary}
              </p>

              <div className="flex flex-wrap items-center gap-4 text-xs text-slate-500 pt-4 border-t border-[#EFECE6]">
                <div>
                  <span className="text-slate-400">Ngày hiệu lực: </span>
                  <span className="font-semibold text-slate-700">{policy.effectiveDate}</span>
                </div>
                <span className="text-slate-300">•</span>
                <div>
                  <span className="text-slate-400">Cập nhật lần cuối: </span>
                  <span className="font-semibold text-slate-700">{policy.lastUpdated}</span>
                </div>
              </div>
            </div>

            {/* Sections List */}
            <div className="divide-y divide-[#E6E1DA]">
              {policy.sections.map((section) => (
                <PolicySection key={section.id} section={section} />
              ))}
            </div>

            {/* Previous / Next Policy Navigator */}
            <div className="mt-12 pt-8 border-t border-[#E6E1DA] grid grid-cols-1 sm:grid-cols-2 gap-4">
              {prevPolicy ? (
                <Link
                  to={prevPolicy.path}
                  className="group p-4 rounded-2xl border border-[#E6E1DA] hover:border-[#B8935A] hover:bg-[#FAF8F5] transition-all flex flex-col items-start"
                >
                  <span className="text-[11px] font-semibold text-slate-400 uppercase tracking-wider group-hover:text-[#B8935A]">
                    &larr; Chính sách trước
                  </span>
                  <span className="text-sm font-bold text-[#0F223D] mt-1 group-hover:text-[#B8935A] transition-colors">
                    {prevPolicy.label}
                  </span>
                </Link>
              ) : (
                <div />
              )}

              {nextPolicy ? (
                <Link
                  to={nextPolicy.path}
                  className="group p-4 rounded-2xl border border-[#E6E1DA] hover:border-[#B8935A] hover:bg-[#FAF8F5] transition-all flex flex-col items-end text-right"
                >
                  <span className="text-[11px] font-semibold text-slate-400 uppercase tracking-wider group-hover:text-[#B8935A]">
                    Chính sách tiếp theo &rarr;
                  </span>
                  <span className="text-sm font-bold text-[#0F223D] mt-1 group-hover:text-[#B8935A] transition-colors">
                    {nextPolicy.label}
                  </span>
                </Link>
              ) : (
                <div />
              )}
            </div>
          </main>
        </div>
      </div>

      {/* Floating Back to Top Button */}
      {showScrollTop && (
        <button
          type="button"
          onClick={scrollToTop}
          aria-label="Cuộn về đầu trang"
          className="fixed bottom-6 right-6 z-30 p-3 sm:p-3.5 rounded-full bg-[#0F223D] text-[#FAF8F5] hover:bg-[#1E3A5F] shadow-elevated transition-all duration-200 focus:outline-none focus:ring-2 focus:ring-[#B8935A]"
        >
          <span className="text-sm sm:text-base">▲</span>
        </button>
      )}
    </div>
  );
};

export default PolicyLayout;
