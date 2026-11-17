import apiClient, { rethrowClientError } from "../../../services/apiClient";
import {
  OVERVIEW_METRICS,
  MONTHLY_GMV_TREND,
  REGIONAL_REVENUE_DISTRIBUTION,
  SECURITY_ALERTS,
  INITIAL_VERIFICATION_ITEMS,
  INITIAL_USERS,
  MOCK_HOTELS_LIST,
  MOCK_BOOKING_ORDERS,
  SETTLEMENT_PARTNERS,
  MOCK_PROMOTIONS,
  MOCK_REVIEWS,
  INITIAL_ROLES,
  INITIAL_PERMISSION_MODULES,
  MOCK_AUDIT_LOGS,
} from "../data/adminMockData";
import type {
  AdminUser,
  BookingOrderItem,
  PromotionCampaign,
  AdminRoleItem,
  RolePermissionModule,
  AuditLogEntry,
  SettlementPartner,
} from "../types/admin";

export const adminApi = {
  // ── 1. Dashboard Overview ──────────────────────────────────────────────
  getDashboardOverview: async (range: string = "month", startDate?: string, endDate?: string) => {
    try {
      const res = await apiClient.get("/admin/dashboard", {
        params: { range, startDate, endDate },
      });
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] getDashboardOverview fallback to mock data:", err);
      const scale =
        range === "today" ? 0.038 : range === "7days" ? 0.245 : range === "custom" ? 0.52 : 1.0;

      const formatVnd = (n: number) => Math.round(n).toLocaleString("de-DE");
      const baseGmv = 48650000000 * scale;
      const baseCommission = baseGmv * 0.125;
      const baseBookings = Math.max(1, Math.round(14820 * scale));

      const gmvChange =
        range === "today"
          ? "+12.6% so với hôm qua"
          : range === "7days"
          ? "+15.8% so với tuần trước"
          : range === "custom" && startDate && endDate
          ? `Kỳ: ${startDate} → ${endDate}`
          : "+18.4% so với tháng trước";

      const badgeChange =
        range === "today" ? "+12.6%" : range === "7days" ? "+15.8%" : range === "custom" ? "+16.2%" : "+18.4%";

      const fallbackMetrics = OVERVIEW_METRICS.map((m) => {
        if (m.id === "gmv") {
          return { ...m, value: formatVnd(baseGmv), change: gmvChange, badgeText: badgeChange };
        }
        if (m.id === "revenue") {
          return {
            ...m,
            value: formatVnd(baseCommission),
            change: `Take Rate: 12.5% • ${badgeChange}`,
          };
        }
        if (m.id === "bookings") {
          return { ...m, value: formatVnd(baseBookings) };
        }
        if (m.id === "partners") {
          return {
            ...m,
            change:
              range === "today"
                ? "+3 đối tác mới hôm nay"
                : range === "7days"
                ? "+11 đối tác mới 7 ngày qua"
                : range === "custom"
                ? "+24 đối tác trong kỳ"
                : m.change,
            badgeText: range === "today" ? "+3" : range === "7days" ? "+11" : range === "custom" ? "+24" : m.badgeText,
          };
        }
        return m;
      });

      const fallbackTrend =
        range === "today"
          ? [
              { month: "00:00", gmv: 0.12, commission: 0.015 },
              { month: "04:00", gmv: 0.08, commission: 0.01 },
              { month: "08:00", gmv: 0.34, commission: 0.042 },
              { month: "12:00", gmv: 0.62, commission: 0.078 },
              { month: "16:00", gmv: 0.48, commission: 0.06 },
              { month: "20:00", gmv: 0.75, commission: 0.094 },
              { month: "Hiện tại", gmv: 0.89, commission: 0.111 },
            ]
          : range === "7days"
          ? [
              { month: "Thứ 2", gmv: 1.45, commission: 0.18 },
              { month: "Thứ 3", gmv: 1.38, commission: 0.17 },
              { month: "Thứ 4", gmv: 1.62, commission: 0.2 },
              { month: "Thứ 5", gmv: 1.75, commission: 0.22 },
              { month: "Thứ 6", gmv: 2.15, commission: 0.27 },
              { month: "Thứ 7", gmv: 2.48, commission: 0.31 },
              { month: "Chủ nhật", gmv: 2.1, commission: 0.26 },
            ]
          : MONTHLY_GMV_TREND;

      const fallbackRegional = REGIONAL_REVENUE_DISTRIBUTION.map((r) => ({
        ...r,
        revenue: Math.round(r.revenue * scale * 100) / 100,
      }));

      return {
        metrics: fallbackMetrics,
        monthlyTrend: fallbackTrend,
        regionalDistribution: fallbackRegional,
        securityAlerts: SECURITY_ALERTS,
        pendingVerifications: INITIAL_VERIFICATION_ITEMS,
      };
    }
  },

  // ── 2. Users Management (P38) ──────────────────────────────────────────
  getUsers: async (role?: string, status?: string, search?: string): Promise<AdminUser[]> => {
    try {
      const res = await apiClient.get("/admin/users", { params: { role, status, search } });
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] getUsers fallback to mock data:", err);
      return INITIAL_USERS;
    }
  },

  createStaffUser: async (req: {
    fullName: string;
    email: string;
    phone: string;
    password?: string;
    systemRole: string;
    rbacRoleCode?: string;
    department?: string;
  }): Promise<AdminUser | null> => {
    try {
      const res = await apiClient.post("/admin/users", req);
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] createStaffUser fallback:", err);
      return null;
    }
  },

  suspendUser: async (
    id: number | string,
    req: {
      reason: string;
      note: string;
      duration: string;
      sendNotification?: boolean;
      writeAuditLog?: boolean;
    }
  ) => {
    try {
      const numericId =
        typeof id === "string"
          ? id.replace("u-0", "").replace("u-", "").replace("USR-", "")
          : id;
      const res = await apiClient.post(`/admin/users/${numericId}/suspend`, req);
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] suspendUser fallback:", err);
      return null;
    }
  },

  unsuspendUser: async (id: number | string) => {
    try {
      const numericId =
        typeof id === "string"
          ? id.replace("u-0", "").replace("u-", "").replace("USR-", "")
          : id;
      const res = await apiClient.post(`/admin/users/${numericId}/unsuspend`);
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] unsuspendUser fallback:", err);
      return null;
    }
  },

  // ── 3. Hotel Moderation & Onboarding (P36/P42) ─────────────────────────
  getHotels: async (status?: string, city?: string, search?: string): Promise<any[]> => {
    try {
      const res = await apiClient.get("/admin/hotels", { params: { status, city, search } });
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] getHotels fallback to mock data:", err);
      return MOCK_HOTELS_LIST;
    }
  },

  updateHotelStatus: async (
    id: number | string,
    status: string,
    reason?: string,
    note?: string,
    revisionItems?: string[]
  ) => {
    try {
      const numericId =
        typeof id === "string"
          ? id.replace("htl-", "").replace("#HTL-", "").replace("HTL-", "")
          : id;
      const res = await apiClient.put(`/admin/hotels/${numericId}/status`, {
        status,
        reason,
        note,
        revisionItems,
      });
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] updateHotelStatus fallback:", err);
      return null;
    }
  },

  // ── 4. Partner Verification & Onboarding (P35) ─────────────────────────
  getPartners: async () => {
    try {
      const res = await apiClient.get("/admin/partners");
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] getPartners fallback to mock data:", err);
      return INITIAL_VERIFICATION_ITEMS;
    }
  },

  verifyPartner: async (id: string, action: string, reason?: string, note?: string) => {
    try {
      const res = await apiClient.post(`/admin/partners/${id}/verify`, { action, reason, note });
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] verifyPartner fallback:", err);
      return null;
    }
  },

  // ── 5. Bookings Management (P37) ───────────────────────────────────────
  getBookings: async (status?: string, search?: string): Promise<BookingOrderItem[]> => {
    try {
      const res = await apiClient.get("/admin/bookings", { params: { status, search } });
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] getBookings fallback to mock data:", err);
      return MOCK_BOOKING_ORDERS;
    }
  },

  updateBookingStatus: async (id: number | string, status: string, note?: string) => {
    try {
      const numericId = typeof id === "string" ? id.replace("bk-", "").replace("BK-", "") : id;
      const res = await apiClient.post(`/admin/bookings/${numericId}/status`, { status, note });
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] updateBookingStatus fallback:", err);
      return null;
    }
  },

  // ── 6. Finance & Settlements (P45) ─────────────────────────────────────
  getSettlements: async (period?: string, location?: string, search?: string): Promise<SettlementPartner[]> => {
    try {
      const res = await apiClient.get("/admin/finance/settlements", { params: { period, location, search } });
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] getSettlements fallback to mock data:", err);
      return SETTLEMENT_PARTNERS;
    }
  },

  approvePayout: async (id: string, amount: number, note?: string) => {
    try {
      const res = await apiClient.post(`/admin/finance/settlements/${id}/approve`, { amount, note });
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] approvePayout fallback:", err);
      return null;
    }
  },

  // ── 7. Promotions Campaigns (P39) ──────────────────────────────────────
  getPromotions: async (): Promise<any[]> => {
    try {
      const res = await apiClient.get("/admin/promotions");
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] getPromotions fallback to mock data:", err);
      return MOCK_PROMOTIONS;
    }
  },

  createPromotion: async (data: Partial<PromotionCampaign>) => {
    try {
      const res = await apiClient.post("/admin/promotions", data);
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] createPromotion fallback:", err);
      return null;
    }
  },

  togglePromotionStatus: async (id: string) => {
    try {
      const res = await apiClient.post(`/admin/promotions/${id}/toggle-status`);
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] togglePromotionStatus fallback:", err);
      return null;
    }
  },

  deletePromotion: async (id: string) => {
    try {
      await apiClient.delete(`/admin/promotions/${id}`);
      return true;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] deletePromotion fallback:", err);
      return false;
    }
  },

  // ── 8. Review Moderation (P41) ─────────────────────────────────────────
  getFlaggedReviews: async (): Promise<any[]> => {
    try {
      const res = await apiClient.get("/admin/reviews/flagged");
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] getFlaggedReviews fallback to mock data:", err);
      return MOCK_REVIEWS;
    }
  },

  moderateReview: async (id: string, action: string, note?: string) => {
    try {
      const res = await apiClient.post(`/admin/reviews/${id}/moderate`, { action, note });
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] moderateReview fallback:", err);
      return null;
    }
  },

  // ── 9. Roles & Permissions (P40) ───────────────────────────────────────
  getRoles: async (): Promise<AdminRoleItem[]> => {
    try {
      const res = await apiClient.get("/admin/roles");
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] getRoles fallback to mock data:", err);
      return INITIAL_ROLES;
    }
  },

  getRolePermissions: async (roleId: string): Promise<RolePermissionModule[]> => {
    try {
      const res = await apiClient.get(`/admin/roles/${roleId}/permissions`);
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] getRolePermissions fallback to mock data:", err);
      return INITIAL_PERMISSION_MODULES;
    }
  },

  updateRolePermissions: async (roleId: string, modules: RolePermissionModule[]) => {
    try {
      const res = await apiClient.put(`/admin/roles/${roleId}/permissions`, { modules });
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] updateRolePermissions fallback:", err);
      return null;
    }
  },

  // ── 10. Audit Logs (P42) ───────────────────────────────────────────────
  getAuditLogs: async (module?: string, search?: string): Promise<AuditLogEntry[]> => {
    try {
      const res = await apiClient.get("/admin/audit-logs", { params: { module, search } });
      return res.data;
    } catch (err) {
      rethrowClientError(err);
      console.warn("[Admin API] getAuditLogs fallback to mock data:", err);
      return MOCK_AUDIT_LOGS;
    }
  },
};

export default adminApi;
