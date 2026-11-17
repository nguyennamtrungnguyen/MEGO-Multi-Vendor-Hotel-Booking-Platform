import React, { useState, useEffect } from "react";
import { Outlet, useLocation } from "react-router-dom";
import AdminSidebar from "./AdminSidebar";
import AdminHeader from "./AdminHeader";
import AdminFooter from "./AdminFooter";
import adminApi from "../../services/adminApi";

export const AdminLayout: React.FC = () => {
  const [sidebarOpenMobile, setSidebarOpenMobile] = useState(false);
  const [pendingPartnersCount, setPendingPartnersCount] = useState<number>(0);
  const [pendingHotelsCount, setPendingHotelsCount] = useState<number>(0);
  const location = useLocation();

  const loadCounts = async () => {
    try {
      const [partnersData, hotelsData] = await Promise.all([
        adminApi.getPartners().catch(() => []),
        adminApi.getHotels().catch(() => []),
      ]);

      if (Array.isArray(partnersData)) {
        const count = partnersData.filter((p: any) => {
          const s = (p.status || p.approvalStatus || "").toUpperCase();
          return s === "PENDING" || s === "VERIFYING" || s === "NEEDS_REVISION" || s === "NEED_DOCS";
        }).length;
        setPendingPartnersCount(count);
      }

      if (Array.isArray(hotelsData)) {
        const count = hotelsData.filter((h: any) => {
          const s = (h.status || h.approvalStatus || "").toUpperCase();
          return s === "PENDING" || s === "SUSPENDED" || s === "NEEDS_REVISION";
        }).length;
        setPendingHotelsCount(count);
      }
    } catch (e) {
      console.warn("Lỗi tải số lượng hồ sơ chờ duyệt cho Sidebar:", e);
    }
  };

  useEffect(() => {
    loadCounts();
  }, [location.pathname]);

  return (
    <div className="min-h-screen bg-[#F8FAFC] flex font-sans antialiased text-slate-800">
      {/* Sidebar Navigation with dynamic badges */}
      <AdminSidebar
        isOpen={sidebarOpenMobile}
        onCloseMobile={() => setSidebarOpenMobile(false)}
        pendingPartnersCount={pendingPartnersCount}
        pendingHotelsCount={pendingHotelsCount}
      />

      {/* Main App Content Area */}
      <div className="flex-1 flex flex-col min-w-0 lg:pl-72 transition-all duration-300">
        <AdminHeader onToggleSidebar={() => setSidebarOpenMobile(!sidebarOpenMobile)} />

        <main className="flex-1 p-4 sm:p-6 lg:p-8 max-w-[1600px] w-full mx-auto space-y-6">
          <Outlet />
        </main>

        <AdminFooter />
      </div>
    </div>
  );
};

export default AdminLayout;
