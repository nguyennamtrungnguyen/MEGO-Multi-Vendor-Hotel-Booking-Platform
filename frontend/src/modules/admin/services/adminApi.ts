import apiClient from "../../../services/apiClient";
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
  HotelListingItem,
  BookingOrderItem,
  PromotionCampaign,
  AdminRoleItem,
  RolePermissionModule,
  AuditLogEntry,
  SettlementPartner,
} from "../types/admin";

export const adminApi = {
  // ── 1. Dashboard Overview ──────────────────────────────────────────────
  getDashboardOverview: async () => {
    try {
      const res = await apiClient.get("/admin/dashboard");
      return res.data;
    } catch (err) {
      console.warn("[Admin API] getDashboardOverview fallback to mock data:", err);
      return {
        metrics: OVERVIEW_METRICS,
        monthlyTrend: MONTHLY_GMV_TREND,
        regionalDistribution: REGIONAL_REVENUE_DISTRIBUTION,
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
      console.warn("[Admin API] getUsers fallback to mock data:", err);
      return INITIAL_USERS;
    }
  },

  suspendUser: async (id: number | string, req: { reason: string; note: string; duration: string; writeAuditLog?: boolean }) => {
    try {
      const numericId = typeof id === "string" ? id.replace("u-", "").replace("USR-", "") : id;
      const res = await apiClient.post(`/admin/users/${numericId}/suspend`, req);
      return res.data;
    } catch (err) {
      console.warn("[Admin API] suspendUser fallback:", err);
      return null;
    }
  },

  unsuspendUser: async (id: number | string) => {
    try {
      const numericId = typeof id === "string" ? id.replace("u-", "").replace("USR-", "") : id;
      const res = await apiClient.post(`/admin/users/${numericId}/unsuspend`);
      return res.data;
    } catch (err) {
      console.warn("[Admin API] unsuspendUser fallback:", err);
      return null;
    }
  },

  // ── 3. Hotel Moderation (P36) ──────────────────────────────────────────
  getHotels: async (status?: string, city?: string, search?: string): Promise<HotelListingItem[]> => {
    try {
      const res = await apiClient.get("/admin/hotels", { params: { status, city, search } });
      return res.data;
    } catch (err) {
      console.warn("[Admin API] getHotels fallback to mock data:", err);
      return MOCK_HOTELS_LIST;
    }
  },

  updateHotelStatus: async (id: number | string, status: string, note?: string) => {
    try {
      const numericId = typeof id === "string" ? id.replace("htl-", "").replace("HTL-", "") : id;
      const res = await apiClient.put(`/admin/hotels/${numericId}/status`, { status, note });
      return res.data;
    } catch (err) {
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
      console.warn("[Admin API] getPartners fallback to mock data:", err);
      return INITIAL_VERIFICATION_ITEMS;
    }
  },

  verifyPartner: async (id: string, action: string, reason?: string, note?: string) => {
    try {
      const res = await apiClient.post(`/admin/partners/${id}/verify`, { action, reason, note });
      return res.data;
    } catch (err) {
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
      console.warn("[Admin API] getSettlements fallback to mock data:", err);
      return SETTLEMENT_PARTNERS;
    }
  },

  approvePayout: async (id: string, amount: number, note?: string) => {
    try {
      const res = await apiClient.post(`/admin/finance/settlements/${id}/approve`, { amount, note });
      return res.data;
    } catch (err) {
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
      console.warn("[Admin API] getPromotions fallback to mock data:", err);
      return MOCK_PROMOTIONS;
    }
  },

  createPromotion: async (data: Partial<PromotionCampaign>) => {
    try {
      const res = await apiClient.post("/admin/promotions", data);
      return res.data;
    } catch (err) {
      console.warn("[Admin API] createPromotion fallback:", err);
      return null;
    }
  },

  togglePromotionStatus: async (id: string) => {
    try {
      const res = await apiClient.post(`/admin/promotions/${id}/toggle-status`);
      return res.data;
    } catch (err) {
      console.warn("[Admin API] togglePromotionStatus fallback:", err);
      return null;
    }
  },

  deletePromotion: async (id: string) => {
    try {
      await apiClient.delete(`/admin/promotions/${id}`);
      return true;
    } catch (err) {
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
      console.warn("[Admin API] getFlaggedReviews fallback to mock data:", err);
      return MOCK_REVIEWS;
    }
  },

  moderateReview: async (id: string, action: string, note?: string) => {
    try {
      const res = await apiClient.post(`/admin/reviews/${id}/moderate`, { action, note });
      return res.data;
    } catch (err) {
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
      console.warn("[Admin API] getRoles fallback to mock data:", err);
      return INITIAL_ROLES;
    }
  },

  getRolePermissions: async (roleId: string): Promise<RolePermissionModule[]> => {
    try {
      const res = await apiClient.get(`/admin/roles/${roleId}/permissions`);
      return res.data;
    } catch (err) {
      console.warn("[Admin API] getRolePermissions fallback to mock data:", err);
      return INITIAL_PERMISSION_MODULES;
    }
  },

  updateRolePermissions: async (roleId: string, modules: RolePermissionModule[]) => {
    try {
      const res = await apiClient.put(`/admin/roles/${roleId}/permissions`, { modules });
      return res.data;
    } catch (err) {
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
      console.warn("[Admin API] getAuditLogs fallback to mock data:", err);
      return MOCK_AUDIT_LOGS;
    }
  },
};

export default adminApi;
