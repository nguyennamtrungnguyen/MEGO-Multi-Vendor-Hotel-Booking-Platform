import React, { useState, useEffect } from "react";
import { Outlet, useLocation } from "react-router-dom";
import AdminSidebar from "./AdminSidebar";
import AdminHeader from "./AdminHeader";
import AdminFooter from "./AdminFooter";
import ChatWidget from "../../../../components/chat/ChatWidget";
import { CHAT_ADMIN_ENDPOINT } from "../../../../services/chatService";
import adminApi from "../../services/adminApi";
import { listAdminRefunds } from "../../services/adminRefundApi";

export const AdminLayout: React.FC = () => {
  const [sidebarOpenMobile, setSidebarOpenMobile] = useState(false);
  const [pendingPartnersCount, setPendingPartnersCount] = useState<number>(0);
  const [pendingHotelsCount, setPendingHotelsCount] = useState<number>(0);
  const [pendingRefundsCount, setPendingRefundsCount] = useState<number>(0);
  const location = useLocation();

  const loadCounts = async () => {
    try {
      const [partnersData, hotelsData, refundsData] = await Promise.all([
        adminApi.getPartners().catch(() => []),
        adminApi.getHotels().catch(() => []),
        listAdminRefunds("PENDING").catch(() => []),
      ]);
      setPendingRefundsCount(Array.isArray(refundsData) ? refundsData.length : 0);

      if (Array.isArray(partnersData)) {
        // Chỉ đếm hồ sơ đối tác ở trạng thái "Chờ thẩm định" (PENDING / VERIFYING)
        const count = partnersData.filter((p: any) => {
          const raw = String(p.status || p.approvalStatus || "").toUpperCase();
          if (
            raw === "APPROVED" ||
            raw === "REJECTED" ||
            raw === "NEEDS_REVISION" ||
            raw === "NEED_DOCS" ||
            raw === "SUSPENDED"
          ) {
            return false;
          }
          return true;
        }).length;
        setPendingPartnersCount(count);
      }

      if (Array.isArray(hotelsData)) {
        // Chỉ đếm hồ sơ khách sạn ở trạng thái "Chờ xét duyệt" (PENDING)
        const count = hotelsData.filter((h: any) => {
          const raw = String(h.approvalStatus || h.status || "").toUpperCase();
          if (
            raw === "APPROVED" ||
            raw === "LIVE" ||
            raw === "ACTIVE" ||
            raw === "NEEDS_REVISION" ||
            raw === "SUSPENDED" ||
            raw === "REVISION" ||
            raw === "REJECTED"
          ) {
            return false;
          }
          return true;
        }).length;
        setPendingHotelsCount(count);
      }
    } catch (e) {
      console.warn("Lỗi tải số lượng hồ sơ chờ duyệt cho Sidebar:", e);
    }
  };

  useEffect(() => {
    loadCounts();
    const handleCountsChanged = () => loadCounts();
    window.addEventListener("mego_admin_counts_changed", handleCountsChanged);
    // Hồ sơ chờ duyệt và hoàn tiền chờ xử lý có thể phát sinh bất cứ lúc nào: làm mới mỗi 30 giây và khi quay lại tab
    const timer = window.setInterval(loadCounts, 30_000);
    window.addEventListener("focus", handleCountsChanged);
    return () => {
      window.clearInterval(timer);
      window.removeEventListener("focus", handleCountsChanged);
      window.removeEventListener("mego_admin_counts_changed", handleCountsChanged);
    };
  }, [location.pathname]);

  return (
    <div className="min-h-screen bg-[#F8FAFC] flex font-sans antialiased text-slate-800">
      {/* Sidebar Navigation with dynamic badges */}
      <AdminSidebar
        isOpen={sidebarOpenMobile}
        onCloseMobile={() => setSidebarOpenMobile(false)}
        pendingPartnersCount={pendingPartnersCount}
        pendingHotelsCount={pendingHotelsCount}
        pendingRefundsCount={pendingRefundsCount}
      />

      {/* Main App Content Area */}
      <div className="flex-1 flex flex-col min-w-0 lg:pl-72 transition-all duration-300">
        <AdminHeader onToggleSidebar={() => setSidebarOpenMobile(!sidebarOpenMobile)} />

        <main className="flex-1 p-4 sm:p-6 lg:p-8 max-w-[1600px] w-full mx-auto space-y-6">
          <Outlet />
        </main>

        <AdminFooter />
      </div>
      <ChatWidget role="ADMIN" endpoint={CHAT_ADMIN_ENDPOINT} />
    </div>
  );
};

export default AdminLayout;
