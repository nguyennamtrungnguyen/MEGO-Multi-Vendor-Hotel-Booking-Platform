import React, { useState, useEffect, useMemo } from "react";
import adminApi from "../services/adminApi";
import { toast } from "react-toastify";

export interface PromotionItem {
  id: string;
  code: string;
  name: string;
  description?: string;
  tierBadge?: string;
  scopeBadge?: string;
  scope?: "PLATFORM" | "PARTNER";
  discountType: "percent" | "fixed";
  discountValue?: number;
  maxDiscount?: number;
  minOrderAmount?: number;
  minNights?: number;
  discountDisplay: string;
  discountMaxDisplay?: string;
  minSpendDisplay: string;
  usageCount: number;
  usageLimit: number;
  usagePercent: number;
  budgetTotal?: number;
  budgetUsed?: number;
  budgetUsedDisplay: string;
  budgetTotalDisplay: string;
  warningAlert?: string;
  status: "active" | "scheduled" | "paused" | "expired";
  active?: boolean;
  startDate?: string;
  endDate?: string;
  targetAudience?: "ALL" | "VIP" | "NEW";
  accommodationType?: string;
}

// Dữ liệu mặc định đồng bộ chuẩn với database/admin_test_data.sql
const DEFAULT_PLATFORM_VOUCHERS: PromotionItem[] = [
  {
    id: "9",
    code: "MEGOTET2027",
    name: "Đại Tiệc Du Lịch Tết Đinh Mùi 2027",
    description: "Kích cầu du xuân Tết 2027 toàn quốc, áp dụng cho tất cả booking đạt chuẩn",
    tierBadge: "Đại tiệc Tết",
    scopeBadge: "Toàn sàn MeGo",
    scope: "PLATFORM",
    discountType: "percent",
    discountValue: 25,
    maxDiscount: 1500000,
    minOrderAmount: 3500000,
    minNights: 2,
    discountDisplay: "Giảm 25%",
    discountMaxDisplay: "Tối đa 1.500.000đ",
    minSpendDisplay: "Từ 3.500.000đ",
    usageCount: 3420,
    usageLimit: 5000,
    usagePercent: 68.4,
    budgetUsed: 3847500000,
    budgetTotal: 5625000000,
    budgetUsedDisplay: "3.85 Tỷ",
    budgetTotalDisplay: "5.63 Tỷ",
    status: "active",
    active: true,
    startDate: "2026-11-12",
    endDate: "2027-01-16",
    targetAudience: "ALL",
    accommodationType: "ALL",
  },
  {
    id: "10",
    code: "SUMMERSUN15",
    name: "Ưu Đãi Nghỉ Dưỡng Biển Đà Nẵng - Phú Quốc",
    description: "Trợ giá cho chuỗi khách sạn & resort ven biển hè thu 2026",
    tierBadge: "Biển Đảo",
    scopeBadge: "Toàn sàn MeGo",
    scope: "PLATFORM",
    discountType: "percent",
    discountValue: 15,
    maxDiscount: 800000,
    minOrderAmount: 2000000,
    minNights: 1,
    discountDisplay: "Giảm 15%",
    discountMaxDisplay: "Tối đa 800.000đ",
    minSpendDisplay: "Từ 2.000.000đ",
    usageCount: 2810,
    usageLimit: 3000,
    usagePercent: 93.7,
    budgetUsed: 1686000000,
    budgetTotal: 1800000000,
    budgetUsedDisplay: "1.69 Tỷ",
    budgetTotalDisplay: "1.80 Tỷ",
    warningAlert: "Cảnh báo: Đã dùng > 93% hạn mức!",
    status: "active",
    active: true,
    startDate: "2026-11-02",
    endDate: "2027-01-01",
    targetAudience: "ALL",
    accommodationType: "RESORT",
  },
  {
    id: "11",
    code: "LUXURYRESORT500K",
    name: "Trợ Giá Trực Tiếp 500K Cho Resort 5 Sao",
    description: "Trợ giá tiền mặt độc quyền đối với các khu nghỉ dưỡng cao cấp 5 sao",
    tierBadge: "Đặc quyền VIP",
    scopeBadge: "Toàn sàn MeGo",
    scope: "PLATFORM",
    discountType: "fixed",
    discountValue: 500000,
    maxDiscount: 500000,
    minOrderAmount: 4500000,
    minNights: 2,
    discountDisplay: "Giảm 500.000đ",
    discountMaxDisplay: "Cố định tiền mặt",
    minSpendDisplay: "Từ 4.500.000đ",
    usageCount: 890,
    usageLimit: 1500,
    usagePercent: 59.3,
    budgetUsed: 445000000,
    budgetTotal: 750000000,
    budgetUsedDisplay: "445 Tr",
    budgetTotalDisplay: "750 Tr",
    status: "active",
    active: true,
    startDate: "2026-11-07",
    endDate: "2026-12-17",
    targetAudience: "VIP",
    accommodationType: "RESORT",
  },
  {
    id: "12",
    code: "NEWMEMBER100K",
    name: "Quà Tặng Bạn Mới Đặt Phòng Lần Đầu",
    description: "Voucher chào mừng thành viên mới đăng ký tài khoản MeGo đặt chuyến đi đầu tiên",
    tierBadge: "Khách hàng mới",
    scopeBadge: "Toàn sàn MeGo",
    scope: "PLATFORM",
    discountType: "fixed",
    discountValue: 100000,
    maxDiscount: 100000,
    minOrderAmount: 600000,
    minNights: 1,
    discountDisplay: "Giảm 100.000đ",
    discountMaxDisplay: "Cố định / đơn",
    minSpendDisplay: "Từ 600.000đ",
    usageCount: 4120,
    usageLimit: 10000,
    usagePercent: 41.2,
    budgetUsed: 412000000,
    budgetTotal: 1000000000,
    budgetUsedDisplay: "412 Tr",
    budgetTotalDisplay: "1.0 Tỷ",
    status: "paused",
    active: false,
    startDate: "2026-10-18",
    endDate: "2027-02-15",
    targetAudience: "NEW",
    accommodationType: "ALL",
  },
];

const ANTI_FRAUD_LOGS = [
  {
    id: "log-1",
    time: "17/11/2026 22:15:04",
    code: "MEGOTET2027",
    customer: "nguyen.van.anh@gmail.com (ID: #1042)",
    device: "iPhone 15 Pro • IP: 14.162.140.21",
    action: "Áp mã thành công đơn #BK-2026-9081",
    discount: "-875.000 đ",
    risk: "Thấp",
    status: "Hợp lệ",
  },
  {
    id: "log-2",
    time: "17/11/2026 21:40:12",
    code: "NEWMEMBER100K",
    customer: "clone_acc_892@tempmail.com (ID: #4912)",
    device: "Chrome Desktop • IP: 118.69.182.90",
    action: "Chặn tự động: Trùng Device ID với tài khoản #4890",
    discount: "0 đ",
    risk: "Rất cao",
    status: "Đã chặn",
  },
  {
    id: "log-3",
    time: "17/11/2026 20:05:33",
    code: "SUMMERSUN15",
    customer: "le.quang.thinh@vnn.vn (ID: #2214)",
    device: "Samsung S24 Ultra • IP: 42.116.12.78",
    action: "Áp mã thành công đơn #BK-2026-9045",
    discount: "-480.000 đ",
    risk: "Thấp",
    status: "Hợp lệ",
  },
  {
    id: "log-4",
    time: "17/11/2026 19:12:48",
    code: "LUXURYRESORT500K",
    customer: "tranthimydung@fpt.edu.vn (ID: #3301)",
    device: "iPad Air 5 • IP: 171.244.18.99",
    action: "Cảnh báo tần suất: Áp dụng lần 2 trong 48 giờ",
    discount: "-500.000 đ",
    risk: "Trung bình",
    status: "Đã duyệt thủ công",
  },
];

export const AdminPromotionsPage: React.FC = () => {
  const [campaigns, setCampaigns] = useState<PromotionItem[]>(DEFAULT_PLATFORM_VOUCHERS);
  const [loading, setLoading] = useState<boolean>(false);
  const [activeMainTab, setActiveMainTab] = useState<"campaigns" | "budget" | "anti_fraud">("campaigns");

  // Filter states
  const [statusFilter, setStatusFilter] = useState<"ALL" | "active" | "scheduled" | "paused" | "expired">("ALL");
  const [searchKeyword, setSearchKeyword] = useState<string>("");
  const [typeFilter, setTypeFilter] = useState<string>("ALL");
  const [scopeFilter, setScopeFilter] = useState<string>("ALL");

  // Selection & Detail Drawer
  const [selectedCampaign, setSelectedCampaign] = useState<PromotionItem | null>(null);

  // 5-Step Wizard Modal State
  const [showCreateModal, setShowCreateModal] = useState<boolean>(false);
  const [wizardStep, setWizardStep] = useState<number>(1);

  // Form Fields for 5 Steps
  // Bước 1: Thông tin chiến dịch
  const [formName, setFormName] = useState<string>("");
  const [formCode, setFormCode] = useState<string>("");
  const [formDescription, setFormDescription] = useState<string>("");

  // Bước 2: Thiết lập ưu đãi (để trống hiển thị placeholder gợi ý mờ, không điền cứng)
  const [formDiscountType, setFormDiscountType] = useState<"percent" | "fixed">("percent");
  const [formValue, setFormValue] = useState<string>("");
  const [formMaxDiscount, setFormMaxDiscount] = useState<string>("");
  const [formMinOrder, setFormMinOrder] = useState<string>("");
  const [formMinNights, setFormMinNights] = useState<number>(1);

  // Bước 3: Phạm vi áp dụng
  const [formAccommodationType, setFormAccommodationType] = useState<string>("ALL");
  const [formTargetAudience, setFormTargetAudience] = useState<"ALL" | "VIP" | "NEW">("ALL");

  // Bước 4: Ngân sách và điều kiện
  const [formBudgetTotal, setFormBudgetTotal] = useState<string>("");
  const [formUsageLimit, setFormUsageLimit] = useState<string>("");
  const [formLimitPerAccount, setFormLimitPerAccount] = useState<number>(1);
  const [formAllowCombine, setFormAllowCombine] = useState<boolean>(false);

  // Bước 5: Thời gian & Xác nhận
  const [formStartDate, setFormStartDate] = useState<string>(new Date().toISOString().split("T")[0]);
  const [formEndDate, setFormEndDate] = useState<string>(
    new Date(Date.now() + 60 * 24 * 60 * 60 * 1000).toISOString().split("T")[0]
  );
  const [isSubmitting, setIsSubmitting] = useState<boolean>(false);

  // Anti-fraud rules toggles
  const [ruleOneDevice, setRuleOneDevice] = useState<boolean>(true);
  const [ruleRateLimit, setRuleRateLimit] = useState<boolean>(true);
  const [ruleAutoHalt, setRuleAutoHalt] = useState<boolean>(true);
  const [ruleRefundRevoke, setRuleRefundRevoke] = useState<boolean>(true);

  // Load promotions from backend
  const fetchPromotions = async () => {
    setLoading(true);
    try {
      const data = await adminApi.getPromotions();
      if (data && Array.isArray(data) && data.length > 0) {
        setCampaigns(
          data.map((item: any) => ({
            id: String(item.id),
            code: item.code,
            name: item.name,
            description: item.description,
            tierBadge: item.tierBadge,
            scopeBadge: item.scopeBadge || "Toàn sàn MeGo",
            scope: item.scope || "PLATFORM",
            discountType: item.discountType === "fixed" ? "fixed" : "percent",
            discountValue: item.discountValue,
            maxDiscount: item.maxDiscount,
            minOrderAmount: item.minOrderAmount,
            minNights: item.minNights || 1,
            discountDisplay: item.discountDisplay || (item.discountType === "fixed" ? `${item.discountValue}đ` : `${item.discountValue}%`),
            discountMaxDisplay: item.discountMaxDisplay,
            minSpendDisplay: item.minSpendDisplay || "Từ 0đ",
            usageCount: item.usageCount || 0,
            usageLimit: item.usageLimit || 1000,
            usagePercent: item.usagePercent || 0,
            budgetTotal: item.budgetTotal,
            budgetUsed: item.budgetUsed,
            budgetUsedDisplay: item.budgetUsedDisplay || "0 đ",
            budgetTotalDisplay: item.budgetTotalDisplay || "0 đ",
            warningAlert: item.warningAlert,
            status: item.status || (item.active ? "active" : "paused"),
            active: item.active !== undefined ? item.active : item.status === "active",
            startDate: item.startDate,
            endDate: item.endDate,
            targetAudience: item.targetAudience || "ALL",
            accommodationType: item.accommodationType || "ALL",
          }))
        );
      }
    } catch (err) {
      console.warn("Lỗi tải khuyến mãi, sử dụng danh sách chuẩn:", err);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchPromotions();
  }, []);

  // Format Helper
  const formatVndNumber = (val: number | undefined) => {
    if (!val) return "0 đ";
    return val.toLocaleString("vi-VN") + " đ";
  };

  // KPIs Calculations based on real list
  const kpiStats = useMemo(() => {
    const totalCount = campaigns.length;
    const activeCount = campaigns.filter((c) => c.status === "active").length;
    const totalUsage = campaigns.reduce((sum, c) => sum + (c.usageCount || 0), 0);

    // Tính tổng ngân sách đã dùng và dự toán
    let totalBudget = 0;
    let usedBudget = 0;
    campaigns.forEach((c) => {
      if (c.budgetTotal) {
        totalBudget += c.budgetTotal;
      } else {
        totalBudget += (c.usageLimit || 1000) * (c.discountType === "fixed" ? (c.discountValue || 100000) : 250000);
      }

      if (c.budgetUsed) {
        usedBudget += c.budgetUsed;
      } else {
        usedBudget += (c.usageCount || 0) * (c.discountType === "fixed" ? (c.discountValue || 100000) : 250000);
      }
    });

    const remainingBudget = Math.max(0, totalBudget - usedBudget);
    const estimatedGmv = usedBudget * 6.4; // Tỷ lệ kéo GMV ~6.4x

    return {
      totalCount,
      activeCount,
      totalUsage,
      totalBudget,
      usedBudget,
      remainingBudget,
      estimatedGmv,
    };
  }, [campaigns]);

  // Filtered Campaigns
  const filteredCampaigns = useMemo(() => {
    return campaigns.filter((c) => {
      // Tab status filter
      if (statusFilter !== "ALL" && c.status !== statusFilter) {
        return false;
      }
      // Search keyword
      if (searchKeyword.trim()) {
        const q = searchKeyword.toLowerCase();
        const matchCode = c.code.toLowerCase().includes(q);
        const matchName = c.name.toLowerCase().includes(q);
        if (!matchCode && !matchName) return false;
      }
      // Discount type filter
      if (typeFilter !== "ALL" && c.discountType !== typeFilter) {
        return false;
      }
      // Scope filter
      if (scopeFilter !== "ALL") {
        if (scopeFilter === "PLATFORM" && c.scope !== "PLATFORM") return false;
        if (scopeFilter === "PARTNER" && c.scope !== "PARTNER") return false;
      }
      return true;
    });
  }, [campaigns, statusFilter, searchKeyword, typeFilter, scopeFilter]);

  // Toggle status
  const handleToggleStatus = async (c: PromotionItem) => {
    try {
      const updated = await adminApi.togglePromotionStatus(c.id);
      if (updated) {
        toast.success(`Đã đổi trạng thái voucher "${c.code}" thành công!`);
        fetchPromotions();
      } else {
        // Fallback local update
        setCampaigns((prev) =>
          prev.map((item) =>
            item.id === c.id
              ? {
                  ...item,
                  status: item.status === "active" ? "paused" : "active",
                  active: item.status !== "active",
                }
              : item
          )
        );
        toast.info(`Đã đổi trạng thái "${c.code}"!`);
      }
    } catch {
      toast.error("Không thể thay đổi trạng thái lúc này.");
    }
  };

  // Delete Campaign
  const handleDeleteCampaign = async (c: PromotionItem) => {
    if (!window.confirm(`Bạn có chắc chắn muốn xóa chiến dịch "${c.name}" (${c.code})? Hành động này không thể hoàn tác.`)) {
      return;
    }
    try {
      const ok = await adminApi.deletePromotion(c.id);
      if (ok) {
        toast.success(`Đã xóa chiến dịch "${c.code}" thành công!`);
        setCampaigns((prev) => prev.filter((item) => item.id !== c.id));
        if (selectedCampaign?.id === c.id) setSelectedCampaign(null);
      } else {
        setCampaigns((prev) => prev.filter((item) => item.id !== c.id));
        toast.info(`Đã gỡ chiến dịch "${c.code}"!`);
      }
    } catch {
      toast.error("Lỗi khi xóa chiến dịch.");
    }
  };

  // Tự động ước tính ngân sách dự kiến khớp 100% công thức Backend (AdminPromotionService.mapToDto)
  const estimatedBudget = useMemo(() => {
    const clean = (str: string) => Number(str.replace(/[^0-9]/g, "")) || 0;
    const limit = Number(formUsageLimit) || 0;
    if (limit <= 0) return 0;
    let avgPerUnit = 0;
    if (formDiscountType === "percent") {
      const maxD = clean(formMaxDiscount);
      avgPerUnit = maxD > 0 ? maxD * 0.75 : 150000;
    } else {
      const val = clean(formValue);
      avgPerUnit = val > 0 ? val : 100000;
    }
    return Math.round(avgPerUnit * limit);
  }, [formDiscountType, formValue, formMaxDiscount, formUsageLimit]);

  // Open Create Wizard
  const handleOpenCreateModal = () => {
    setWizardStep(1);
    setFormName("");
    setFormCode("");
    setFormDescription("");
    setFormDiscountType("percent");
    setFormValue("");
    setFormMaxDiscount("");
    setFormMinOrder("");
    setFormMinNights(1);
    setFormAccommodationType("ALL");
    setFormTargetAudience("ALL");
    setFormBudgetTotal("");
    setFormUsageLimit("");
    setFormLimitPerAccount(1);
    setFormAllowCombine(false);
    setFormStartDate(new Date().toISOString().split("T")[0]);
    setFormEndDate(new Date(Date.now() + 60 * 24 * 60 * 60 * 1000).toISOString().split("T")[0]);
    setShowCreateModal(true);
  };

  // Submit Create Campaign
  const handleSubmitCampaign = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!formCode.trim()) {
      toast.error("Vui lòng nhập mã voucher!");
      setWizardStep(1);
      return;
    }
    if (!formName.trim()) {
      toast.error("Vui lòng nhập tên chiến dịch!");
      setWizardStep(1);
      return;
    }

    if (!formStartDate || !formEndDate) {
      toast.error("Vui lòng chọn ngày bắt đầu và ngày kết thúc khuyến mãi!");
      setWizardStep(4);
      return;
    }
    if (formEndDate < formStartDate) {
      toast.error("Ngày kết thúc không được nhỏ hơn ngày bắt đầu!");
      setWizardStep(4);
      return;
    }

    setIsSubmitting(true);
    try {
      const cleanNum = (str: string) => Number(str.replace(/[^0-9]/g, "")) || 0;
      const parsedValue = Number(formValue.replace(/[^0-9.]/g, "")) || (formDiscountType === "percent" ? 15 : 100000);
      const parsedMaxDiscount = cleanNum(formMaxDiscount);
      const parsedMinOrder = cleanNum(formMinOrder);
      const parsedLimit = Number(formUsageLimit) || 1000;
      const parsedBudget = estimatedBudget > 0 ? estimatedBudget : cleanNum(formBudgetTotal);

      const payload = {
        code: formCode.toUpperCase().trim(),
        name: formName.trim(),
        description: formDescription.trim(),
        tierBadge: formDiscountType === "percent" ? "Ưu đãi % Giá trị" : "Trợ giá Trực tiếp",
        scopeBadge: "Toàn sàn MeGo",
        discountType: formDiscountType,
        discountValue: parsedValue,
        maxDiscount: parsedMaxDiscount > 0 ? parsedMaxDiscount : undefined,
        minOrderAmount: parsedMinOrder > 0 ? parsedMinOrder : undefined,
        minNights: formMinNights,
        usageLimit: parsedLimit,
        budgetTotal: parsedBudget,
        discountDisplay: formDiscountType === "percent" ? `Giảm ${parsedValue}%` : `Giảm ${parsedValue.toLocaleString("vi-VN")}đ`,
        discountMaxDisplay:
          formDiscountType === "percent"
            ? parsedMaxDiscount > 0
              ? `Tối đa ${parsedMaxDiscount.toLocaleString("vi-VN")}đ`
              : "Không giới hạn"
            : "Cố định / đơn",
        minSpendDisplay: parsedMinOrder > 0 ? `Từ ${parsedMinOrder.toLocaleString("vi-VN")}đ` : "Không giới hạn",
        budgetTotalDisplay:
          parsedBudget >= 1e9
            ? `${(parsedBudget / 1e9).toFixed(1)} Tỷ`
            : `${Math.round(parsedBudget / 1e6).toLocaleString("vi-VN")} Tr`,
        status: "active",
        startDate: formStartDate,
        endDate: formEndDate,
        targetAudience: formTargetAudience,
        accommodationType: formAccommodationType,
      };

      const res = await adminApi.createPromotion(payload);
      if (res) {
        toast.success(`🎉 Đã kích hoạt chiến dịch "${payload.code}" toàn sàn thành công!`);
        setShowCreateModal(false);
        fetchPromotions();
      } else {
        // Fallback add to list
        const fallbackItem: PromotionItem = {
          id: `c-${Date.now()}`,
          code: payload.code,
          name: payload.name,
          description: payload.description,
          tierBadge: payload.tierBadge,
          scopeBadge: payload.scopeBadge,
          scope: "PLATFORM",
          discountType: payload.discountType,
          discountValue: payload.discountValue,
          maxDiscount: payload.maxDiscount,
          minOrderAmount: payload.minOrderAmount,
          minNights: payload.minNights,
          discountDisplay: payload.discountDisplay,
          discountMaxDisplay: payload.discountMaxDisplay,
          minSpendDisplay: payload.minSpendDisplay,
          usageCount: 0,
          usageLimit: payload.usageLimit,
          usagePercent: 0,
          budgetTotal: payload.budgetTotal,
          budgetUsed: 0,
          budgetUsedDisplay: "0 đ",
          budgetTotalDisplay: payload.budgetTotalDisplay,
          status: "active",
          active: true,
          startDate: payload.startDate,
          endDate: payload.endDate,
          targetAudience: payload.targetAudience as any,
          accommodationType: payload.accommodationType,
        };
        setCampaigns([fallbackItem, ...campaigns]);
        toast.success(`🎉 Đã phát hành Voucher "${payload.code}" thành công!`);
        setShowCreateModal(false);
      }
    } catch (err: any) {
      toast.error(err?.response?.data?.message || "Không thể tạo chiến dịch khuyến mãi.");
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="space-y-6 pb-12">
      {/* ── HEADER BREADCRUMB & TITLE ── */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-2 border-b border-slate-200/60">
        <div>
          <div className="text-[11px] font-semibold text-slate-400 mb-1 flex items-center gap-1.5">
            <span>Quản trị Hệ thống</span>
            <span>&gt;</span>
            <span>Kinh doanh &amp; Tài chính</span>
            <span>&gt;</span>
            <span className="text-slate-600 font-bold">Khuyến mãi Toàn sàn (Platform Vouchers)</span>
          </div>
          <div className="flex items-center gap-2.5">
            <h1 className="text-xl sm:text-2xl font-black text-slate-900 tracking-tight">
              Trung tâm Điều hành Khuyến mãi Toàn sàn
            </h1>
            <span className="text-xs font-bold px-2.5 py-0.5 rounded-full bg-blue-50 text-blue-700 border border-blue-200">
              Platform Marketing Hub
            </span>
          </div>
          <p className="text-xs text-slate-500 mt-1 max-w-3xl">
            Tạo, theo dõi, kiểm soát trần ngân sách tài trợ 100% từ MeGo và quản trị toàn diện các chương trình ưu đãi,
            kích cầu du lịch và ngăn ngừa gian lận đặt phòng chéo.
          </p>
        </div>

        <div className="flex items-center gap-2.5 self-start sm:self-auto">
          <button
            type="button"
            onClick={fetchPromotions}
            className="px-3 py-2 bg-white hover:bg-slate-50 text-slate-700 text-xs font-bold rounded-xl border border-slate-200 transition-colors shadow-2xs flex items-center gap-1.5"
            title="Làm mới dữ liệu từ Database"
          >
            <span>🔄</span>
            <span>Làm mới</span>
          </button>
          <button
            type="button"
            onClick={handleOpenCreateModal}
            className="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold rounded-xl shadow-sm shadow-blue-500/20 transition-all flex items-center gap-2 active:scale-95"
          >
            <span className="text-base leading-none font-bold">+</span>
            <span>Tạo Chiến Dịch Mới</span>
          </button>
        </div>
      </div>

      {/* ── 1. THANH THỐNG KÊ TỔNG QUAN (5 THẺ THỐNG KÊ ĐỒNG NHẤT ADMIN PORTAL) ── */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3.5">
        {/* Card 1: Tổng số chiến dịch */}
        <button
          type="button"
          onClick={() => {
            setActiveMainTab("campaigns");
            setStatusFilter("ALL");
          }}
          className={`text-left bg-white p-4 rounded-2xl border shadow-2xs transition-all hover:shadow-sm ${
            statusFilter === "ALL" && activeMainTab === "campaigns"
              ? "ring-2 ring-blue-600 border-blue-500"
              : "border-slate-200/80"
          }`}
        >
          <div className="flex items-center justify-between mb-2">
            <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">Tổng số chiến dịch</span>
            <span className="text-base">📦</span>
          </div>
          <div className="text-2xl font-black text-slate-900">{kpiStats.totalCount}</div>
          <div className="text-[11px] text-slate-400 mt-1">Hồ sơ ưu đãi toàn sàn</div>
        </button>

        {/* Card 2: Đang hoạt động */}
        <button
          type="button"
          onClick={() => {
            setActiveMainTab("campaigns");
            setStatusFilter("active");
          }}
          className={`text-left bg-white p-4 rounded-2xl border shadow-2xs transition-all hover:shadow-sm ${
            statusFilter === "active" && activeMainTab === "campaigns"
              ? "ring-2 ring-blue-600 border-blue-500"
              : "border-slate-200/80"
          }`}
        >
          <div className="flex items-center justify-between mb-2">
            <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">Đang hoạt động</span>
            <span className="text-base">✅</span>
          </div>
          <div className="text-2xl font-black text-emerald-600">{kpiStats.activeCount}</div>
          <div className="text-[11px] text-slate-400 mt-1">Sẵn sàng áp dụng đặt phòng</div>
        </button>

        {/* Card 3: Lượt dùng voucher */}
        <button
          type="button"
          onClick={() => {
            setActiveMainTab("campaigns");
          }}
          className="text-left bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs transition-all hover:shadow-sm"
        >
          <div className="flex items-center justify-between mb-2">
            <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">Lượt dùng voucher</span>
            <span className="text-base">⏳</span>
          </div>
          <div className="text-2xl font-black text-blue-600">{kpiStats.totalUsage.toLocaleString("vi-VN")}</div>
          <div className="text-[11px] text-slate-400 mt-1">Lượt khách đã khấu trừ thực tế</div>
        </button>

        {/* Card 4: Ngân sách đã dùng */}
        <button
          type="button"
          onClick={() => setActiveMainTab("budget")}
          className={`text-left bg-white p-4 rounded-2xl border shadow-2xs transition-all hover:shadow-sm ${
            activeMainTab === "budget" ? "ring-2 ring-blue-600 border-blue-500" : "border-slate-200/80"
          }`}
        >
          <div className="flex items-center justify-between mb-2">
            <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">Ngân sách đã dùng</span>
            <span className="text-base">💳</span>
          </div>
          <div className="text-2xl font-black text-amber-600">
            {(kpiStats.usedBudget / 1e9).toFixed(2)} Tỷ ₫
          </div>
          <div className="text-[11px] text-slate-400 mt-1">Đã khấu trừ trực tiếp cho khách</div>
        </button>

        {/* Card 5: Ngân sách còn lại */}
        <button
          type="button"
          onClick={() => setActiveMainTab("budget")}
          className="text-left bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs transition-all hover:shadow-sm"
        >
          <div className="flex items-center justify-between mb-2">
            <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">Ngân sách còn lại</span>
            <span className="text-base">🏦</span>
          </div>
          <div className="text-2xl font-black text-slate-900">
            {(kpiStats.remainingBudget / 1e9).toFixed(2)} Tỷ ₫
          </div>
          <div className="text-[11px] text-slate-400 mt-1">Hạn mức tài trợ khả dụng</div>
        </button>
      </div>

      {/* ── 2. ĐIỀU HƯỚNG TAB CHÍNH (3 TABS) ── */}
      <div className="flex items-center gap-2 border-b border-slate-200/80 text-xs font-bold text-slate-600">
        <button
          type="button"
          onClick={() => setActiveMainTab("campaigns")}
          className={`pb-3 px-3 transition-colors flex items-center gap-2 border-b-2 ${
            activeMainTab === "campaigns"
              ? "border-blue-600 text-blue-700 font-black"
              : "border-transparent hover:text-slate-900"
          }`}
        >
          <span>Quản lý Chiến dịch &amp; Voucher</span>
          <span className="px-1.5 py-0.5 rounded-full text-[10px] bg-blue-100 text-blue-800 font-bold">
            {campaigns.length}
          </span>
        </button>

        <button
          type="button"
          onClick={() => setActiveMainTab("budget")}
          className={`pb-3 px-3 transition-colors flex items-center gap-2 border-b-2 ${
            activeMainTab === "budget"
              ? "border-blue-600 text-blue-700 font-black"
              : "border-transparent hover:text-slate-900"
          }`}
        >
          <span>Phân bổ &amp; Quản trị Ngân sách</span>
        </button>

        <button
          type="button"
          onClick={() => setActiveMainTab("anti_fraud")}
          className={`pb-3 px-3 transition-colors flex items-center gap-2 border-b-2 ${
            activeMainTab === "anti_fraud"
              ? "border-blue-600 text-blue-700 font-black"
              : "border-transparent hover:text-slate-900"
          }`}
        >
          <span>Cấu hình &amp; Chống Gian lận Voucher</span>
          <span className="px-1.5 py-0.5 rounded-full text-[10px] bg-emerald-100 text-emerald-800 font-bold">
            Active
          </span>
        </button>
      </div>

      {/* ════════════════════════════════════════════════════════════════════════════════════
          TAB 1: QUẢN LÝ CHIẾN DỊCH (BẢNG, BỘ LỌC, TAB TRẠNG THÁI)
         ════════════════════════════════════════════════════════════════════════════════════ */}
      {activeMainTab === "campaigns" && (
        <div className="space-y-4">
          {/* Thanh công cụ: Tabs trạng thái + Bộ lọc tìm kiếm */}
          <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs space-y-3">
            {/* Hàng 1: Tabs trạng thái */}
            <div className="flex flex-wrap items-center gap-2 pb-2 border-b border-slate-100">
              {[
                { key: "ALL", label: "Tất cả chiến dịch", count: campaigns.length },
                {
                  key: "active",
                  label: "Đang hoạt động",
                  count: campaigns.filter((c) => c.status === "active").length,
                  color: "emerald",
                },
                {
                  key: "scheduled",
                  label: "Sắp diễn ra",
                  count: campaigns.filter((c) => c.status === "scheduled").length,
                  color: "blue",
                },
                {
                  key: "paused",
                  label: "Đã tạm dừng",
                  count: campaigns.filter((c) => c.status === "paused").length,
                  color: "amber",
                },
                {
                  key: "expired",
                  label: "Đã kết thúc",
                  count: campaigns.filter((c) => c.status === "expired").length,
                  color: "rose",
                },
              ].map((tab) => (
                <button
                  key={tab.key}
                  type="button"
                  onClick={() => setStatusFilter(tab.key as any)}
                  className={`px-3 py-1.5 rounded-xl text-xs font-bold transition-all flex items-center gap-1.5 ${
                    statusFilter === tab.key
                      ? "bg-blue-600 text-white shadow-xs"
                      : "bg-slate-100/80 hover:bg-slate-200 text-slate-700"
                  }`}
                >
                  <span>{tab.label}</span>
                  <span
                    className={`px-1.5 py-0.2 rounded-full text-[10px] ${
                      statusFilter === tab.key ? "bg-blue-700 text-white" : "bg-white text-slate-600"
                    }`}
                  >
                    {tab.count}
                  </span>
                </button>
              ))}
            </div>

            {/* Hàng 2: Bộ lọc chi tiết & Tìm kiếm */}
            <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-3 text-xs">
              <div className="flex-1 relative">
                <span className="absolute inset-y-0 left-0 pl-3 flex items-center text-slate-400">🔍</span>
                <input
                  type="text"
                  value={searchKeyword}
                  onChange={(e) => setSearchKeyword(e.target.value)}
                  placeholder="Tìm kiếm theo mã voucher, tên chiến dịch..."
                  className="w-full pl-9 pr-4 py-2 bg-slate-50 border border-slate-200 rounded-xl text-slate-800 placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20 focus:bg-white"
                />
              </div>

              <div className="flex flex-wrap items-center gap-2">
                {/* Lọc loại ưu đãi */}
                <select
                  value={typeFilter}
                  onChange={(e) => setTypeFilter(e.target.value)}
                  className="px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl text-slate-700 font-medium focus:outline-none focus:bg-white"
                >
                  <option value="ALL">Mọi loại ưu đãi</option>
                  <option value="percent">Giảm theo %</option>
                  <option value="fixed">Giảm số tiền cố định</option>
                </select>

                {/* Lọc phạm vi */}
                <select
                  value={scopeFilter}
                  onChange={(e) => setScopeFilter(e.target.value)}
                  className="px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl text-slate-700 font-medium focus:outline-none focus:bg-white"
                >
                  <option value="ALL">Mọi phạm vi áp dụng</option>
                  <option value="PLATFORM">Toàn sàn MeGo</option>
                  <option value="PARTNER">Khách sạn đối tác</option>
                </select>

                {(searchKeyword || typeFilter !== "ALL" || scopeFilter !== "ALL" || statusFilter !== "ALL") && (
                  <button
                    type="button"
                    onClick={() => {
                      setSearchKeyword("");
                      setTypeFilter("ALL");
                      setScopeFilter("ALL");
                      setStatusFilter("ALL");
                    }}
                    className="px-3 py-2 text-rose-600 hover:bg-rose-50 rounded-xl font-bold transition-colors"
                  >
                    Xóa lọc
                  </button>
                )}
              </div>
            </div>
          </div>

          {/* BẢNG CHIẾN DỊCH */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs overflow-hidden">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-50/80 border-b border-slate-200/70 text-[11px] font-bold text-slate-400 uppercase tracking-wider">
                  <tr>
                    <th className="py-3.5 px-4 font-semibold">Tên Chiến Dịch &amp; Mã Voucher</th>
                    <th className="py-3.5 px-4 font-semibold">Loại Ưu Đãi</th>
                    <th className="py-3.5 px-4 font-semibold">Phạm Vi Áp Dụng</th>
                    <th className="py-3.5 px-4 font-semibold">Thời Gian Hiệu Lực</th>
                    <th className="py-3.5 px-4 font-semibold">Lượt Dùng / Giới Hạn</th>
                    <th className="py-3.5 px-4 text-right font-semibold">Ngân Sách Sàn Trợ Giá</th>
                    <th className="py-3.5 px-4 text-center font-semibold">Trạng Thái</th>
                    <th className="py-3.5 px-4 text-center font-semibold">Thao Tác</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {loading ? (
                    <tr>
                      <td colSpan={8} className="py-12 text-center text-slate-400">
                        <div className="inline-block w-6 h-6 border-2 border-blue-600 border-t-transparent rounded-full animate-spin mb-2"></div>
                        <div>Đang tải dữ liệu chiến dịch từ máy chủ...</div>
                      </td>
                    </tr>
                  ) : filteredCampaigns.length === 0 ? (
                    <tr>
                      <td colSpan={8} className="py-12 text-center text-slate-400">
                        <div className="text-3xl mb-2">🎟️</div>
                        <div className="font-bold text-slate-600">Không tìm thấy chiến dịch khuyến mãi nào phù hợp</div>
                        <div className="text-xs text-slate-400 mt-1">Thử thay đổi bộ lọc hoặc tạo chiến dịch mới.</div>
                      </td>
                    </tr>
                  ) : (
                    filteredCampaigns.map((c) => (
                      <tr key={c.id} className="hover:bg-slate-50/70 transition-colors">
                        {/* Tên & Mã */}
                        <td className="py-3.5 px-4">
                          <div className="flex items-center gap-2">
                            <span className="font-mono font-black text-xs text-blue-700 bg-blue-50 px-2.5 py-0.5 rounded-lg border border-blue-200">
                              {c.code}
                            </span>
                            {c.tierBadge && (
                              <span className="text-[10px] font-bold text-slate-600 bg-slate-100 px-2 py-0.5 rounded-md">
                                {c.tierBadge}
                              </span>
                            )}
                          </div>
                          <div className="font-bold text-slate-900 mt-1.5">{c.name}</div>
                          {c.description && (
                            <div className="text-[11px] text-slate-400 line-clamp-1 mt-0.5">{c.description}</div>
                          )}
                        </td>

                        {/* Mức ưu đãi */}
                        <td className="py-3.5 px-4">
                          <div className="font-black text-blue-700 text-sm">{c.discountDisplay}</div>
                          <div className="text-[11px] text-slate-500 font-medium">{c.discountMaxDisplay}</div>
                        </td>

                        {/* Phạm vi */}
                        <td className="py-3.5 px-4">
                          <span className="inline-block px-2.5 py-1 rounded-full text-[10px] font-bold bg-slate-100 text-slate-700 mb-1">
                            {c.scopeBadge}
                          </span>
                          <div className="text-[11px] text-slate-500 font-medium">Đơn: {c.minSpendDisplay}</div>
                          {c.minNights && c.minNights > 1 && (
                            <div className="text-[10px] text-slate-400">Tối thiểu {c.minNights} đêm</div>
                          )}
                        </td>

                        {/* Thời gian */}
                        <td className="py-3.5 px-4">
                          <div className="font-medium text-slate-700">
                            {c.startDate ? new Date(c.startDate).toLocaleDateString("vi-VN") : "Bắt đầu"}
                            <span className="text-slate-400 mx-1">→</span>
                            {c.endDate ? new Date(c.endDate).toLocaleDateString("vi-VN") : "Vô thời hạn"}
                          </div>
                          <div className="text-[10px] text-slate-400 mt-0.5">
                            {c.status === "active" ? "Đang mở áp dụng" : c.status === "paused" ? "Đang tạm dừng" : ""}
                          </div>
                        </td>

                        {/* Tiến độ lượt dùng */}
                        <td className="py-3.5 px-4 min-w-[170px]">
                          <div className="flex items-center justify-between text-[11px] font-bold">
                            <span className="text-slate-800">
                              {c.usageCount.toLocaleString("vi-VN")} / {c.usageLimit.toLocaleString("vi-VN")}
                            </span>
                            <span className={c.usagePercent >= 90 ? "text-rose-600 font-black" : "text-blue-600"}>
                              {c.usagePercent}%
                            </span>
                          </div>
                          <div className="w-full h-2 bg-slate-100 rounded-full overflow-hidden mt-1.5">
                            <div
                              className={`h-full rounded-full transition-all duration-300 ${
                                c.usagePercent >= 90 ? "bg-rose-500" : "bg-blue-600"
                              }`}
                              style={{ width: `${Math.min(c.usagePercent, 100)}%` }}
                            ></div>
                          </div>
                          {c.warningAlert && (
                            <span className="text-[10px] font-bold text-rose-600 mt-1 block">
                              ⚠️ {c.warningAlert}
                            </span>
                          )}
                        </td>

                        {/* Ngân sách */}
                        <td className="py-3.5 px-4 text-right">
                          <div className="font-black text-slate-900 text-xs">
                            {c.budgetUsedDisplay} / {c.budgetTotalDisplay}
                          </div>
                          <span className="text-[10px] text-slate-400 font-medium">Đã giải ngân</span>
                        </td>

                        {/* Trạng thái */}
                        <td className="py-3.5 px-4 text-center">
                          {c.status === "active" ? (
                            <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-[10px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">
                              <span className="w-1.5 h-1.5 rounded-full bg-emerald-500"></span>
                              Hoạt động
                            </span>
                          ) : c.status === "paused" ? (
                            <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-[10px] font-bold bg-amber-50 text-amber-700 border border-amber-200">
                              <span className="w-1.5 h-1.5 rounded-full bg-amber-500"></span>
                              Tạm dừng
                            </span>
                          ) : c.status === "scheduled" ? (
                            <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-[10px] font-bold bg-blue-50 text-blue-700 border border-blue-200">
                              <span className="w-1.5 h-1.5 rounded-full bg-blue-500"></span>
                              Sắp diễn ra
                            </span>
                          ) : (
                            <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-[10px] font-bold bg-rose-50 text-rose-700 border border-rose-200">
                              <span className="w-1.5 h-1.5 rounded-full bg-rose-500"></span>
                              Đã kết thúc
                            </span>
                          )}
                        </td>

                        {/* Thao tác */}
                        <td className="py-3.5 px-4 text-center">
                          <div className="flex items-center justify-center gap-1.5">
                            {/* Chi tiết */}
                            <button
                              type="button"
                              onClick={() => setSelectedCampaign(c)}
                              className="px-2.5 py-1 rounded-xl bg-blue-50 hover:bg-blue-600 text-blue-700 hover:text-white border border-blue-200 text-xs font-bold transition-colors"
                              title="Xem chi tiết chiến dịch"
                            >
                              Xem chi tiết
                            </button>

                            {/* Tạm dừng / Tiếp tục */}
                            <button
                              type="button"
                              onClick={() => handleToggleStatus(c)}
                              className={`px-2 py-1 rounded-xl border text-xs font-bold transition-colors ${
                                c.status === "active"
                                  ? "bg-slate-50 hover:bg-slate-200 text-slate-700 border-slate-200"
                                  : "bg-emerald-50 hover:bg-emerald-600 text-emerald-700 hover:text-white border-emerald-200"
                              }`}
                              title={c.status === "active" ? "Tạm dừng chiến dịch" : "Kích hoạt lại chiến dịch"}
                            >
                              {c.status === "active" ? "Tạm dừng" : "Kích hoạt"}
                            </button>

                            {/* Xóa */}
                            <button
                              type="button"
                              onClick={() => handleDeleteCampaign(c)}
                              className="p-1 rounded-lg text-slate-400 hover:text-rose-600 hover:bg-rose-50 text-xs font-bold transition-colors"
                              title="Xóa chiến dịch khỏi hệ thống"
                            >
                              ✕
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>

            {/* Footer Bảng */}
            <div className="p-4 border-t border-slate-100 flex flex-col sm:flex-row items-center justify-between gap-3 text-xs text-slate-500">
              <span>
                Hiển thị <strong>{filteredCampaigns.length}</strong> / <strong>{campaigns.length}</strong> chiến dịch toàn sàn • 100% ngân sách do MeGo bảo lãnh
              </span>
              <div className="flex items-center gap-1">
                <button className="px-2.5 py-1 rounded-lg border border-slate-200 bg-blue-600 text-white font-bold">1</button>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* ════════════════════════════════════════════════════════════════════════════════════
          TAB 2: BÁO CÁO & QUẢN TRỊ NGÂN SÁCH CHIẾN DỊCH
         ════════════════════════════════════════════════════════════════════════════════════ */}
      {activeMainTab === "budget" && (
        <div className="space-y-6">
          {/* Thẻ tổng quan ngân sách */}
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            <div className="bg-white p-5 rounded-2xl border border-slate-200/80 shadow-2xs space-y-2">
              <span className="text-[11px] font-bold text-slate-400 uppercase">Hạn Mức Ngân Sách Được Duyệt 2026</span>
              <div className="text-2xl font-black text-slate-900">
                {(kpiStats.totalBudget / 1e9).toFixed(2)} Tỷ VND
              </div>
              <p className="text-xs text-slate-500">Quỹ tài trợ marketing nền tảng được cấp phép bởi HĐQT MeGo</p>
            </div>

            <div className="bg-white p-5 rounded-2xl border border-slate-200/80 shadow-2xs space-y-2">
              <span className="text-[11px] font-bold text-emerald-600 uppercase">Đã Giải Ngân Trực Tiếp</span>
              <div className="text-2xl font-black text-emerald-700">
                {(kpiStats.usedBudget / 1e9).toFixed(2)} Tỷ VND
              </div>
              <p className="text-xs text-slate-500">
                Tỷ lệ giải ngân:{" "}
                <strong>
                  {Math.round((kpiStats.usedBudget / (kpiStats.totalBudget || 1)) * 100)}%
                </strong>{" "}
                hạn mức
              </p>
            </div>

            <div className="bg-white p-5 rounded-2xl border border-slate-200/80 shadow-2xs space-y-2">
              <span className="text-[11px] font-bold text-blue-600 uppercase">Ngân Sách Khả Dụng Còn Lại</span>
              <div className="text-2xl font-black text-blue-700">
                {(kpiStats.remainingBudget / 1e9).toFixed(2)} Tỷ VND
              </div>
              <p className="text-xs text-slate-500">Sẵn sàng phân bổ cho các chiến dịch mới dịp cuối năm</p>
            </div>
          </div>

          {/* Phân bổ theo phân khúc khách sạn */}
          <div className="bg-white p-6 rounded-2xl border border-slate-200/80 shadow-2xs space-y-4">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="text-base font-black text-slate-900">Phân Bổ Ngân Sách Theo Danh Mục Khách Sạn</h3>
                <p className="text-xs text-slate-500">
                  Tỷ trọng ngân sách thực tế tài trợ khấu trừ trên toàn bộ cơ sở lưu trú
                </p>
              </div>
              <span className="text-xs font-bold px-2.5 py-1 bg-blue-50 text-blue-700 rounded-lg border border-blue-200">
                Bảo lãnh 100% Sàn MeGo
              </span>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
              <div className="p-4 rounded-xl bg-blue-50/70 border border-blue-200 space-y-1">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-bold text-slate-800">Resort &amp; Khách sạn 5*</span>
                  <span className="text-xs font-black text-blue-600">52%</span>
                </div>
                <div className="text-xl font-black text-slate-900">6.50 Tỷ VND</div>
                <span className="text-[10px] text-slate-500 block">Ưu đãi giảm giá trực tiếp 500K - 1.500K</span>
              </div>

              <div className="p-4 rounded-xl bg-teal-50/70 border border-teal-200 space-y-1">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-bold text-slate-800">Boutique &amp; City Hotel 3-4*</span>
                  <span className="text-xs font-black text-teal-600">33%</span>
                </div>
                <div className="text-xl font-black text-slate-900">4.12 Tỷ VND</div>
                <span className="text-[10px] text-slate-500 block">Kích cầu chuyến công tác &amp; du lịch ngắn ngày</span>
              </div>

              <div className="p-4 rounded-xl bg-amber-50/70 border border-amber-200 space-y-1">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-bold text-slate-800">Homestay &amp; Villa</span>
                  <span className="text-xs font-black text-amber-600">15%</span>
                </div>
                <div className="text-xl font-black text-slate-900">1.88 Tỷ VND</div>
                <span className="text-[10px] text-slate-500 block">Thu hút giới trẻ du lịch trải nghiệm</span>
              </div>
            </div>

            <div className="p-3 bg-slate-50 rounded-xl border border-slate-200/70 text-xs text-slate-600 flex items-start gap-2">
              <span className="text-base">💡</span>
              <div>
                <strong>Chính sách khấu trừ dòng tiền:</strong> Tất cả khoản voucher toàn sàn được MeGo hoàn tiền 100%
                cho đối tác khách sạn trong chu kỳ đối soát thanh toán định kỳ. Đối tác luôn nhận đúng 100% giá bán niêm yết
                trừ phí hoa hồng hệ thống.
              </div>
            </div>
          </div>

          {/* Chi tiết chi phí từng chiến dịch */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs overflow-hidden">
            <div className="p-4 border-b border-slate-100">
              <h3 className="text-sm font-black text-slate-900">Chi Phí Giải Ngân Từng Chiến Dịch &amp; ROI Thực Tế</h3>
            </div>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-50 font-bold text-slate-500 uppercase text-[10px]">
                  <tr>
                    <th className="py-3 px-4">Mã Voucher</th>
                    <th className="py-3 px-4">Tên Chiến Dịch</th>
                    <th className="py-3 px-4">Lượt Sử Dụng</th>
                    <th className="py-3 px-4">Ngân Sách Đã Dùng</th>
                    <th className="py-3 px-4">Tổng Ngân Sách</th>
                    <th className="py-3 px-4">Tỷ Lệ Tiêu Hao</th>
                    <th className="py-3 px-4 text-right">GMV Kéo Theo Ước Tính</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {campaigns.map((c) => (
                    <tr key={c.id} className="hover:bg-slate-50/70">
                      <td className="py-3 px-4 font-mono font-bold text-blue-700">{c.code}</td>
                      <td className="py-3 px-4 font-bold text-slate-800">{c.name}</td>
                      <td className="py-3 px-4 font-medium">{c.usageCount.toLocaleString("vi-VN")} lượt</td>
                      <td className="py-3 px-4 font-bold text-slate-900">{c.budgetUsedDisplay}</td>
                      <td className="py-3 px-4 text-slate-500">{c.budgetTotalDisplay}</td>
                      <td className="py-3 px-4">
                        <div className="flex items-center gap-2">
                          <div className="w-20 bg-slate-100 h-1.5 rounded-full overflow-hidden">
                            <div
                              className="bg-blue-600 h-full rounded-full"
                              style={{ width: `${Math.min(c.usagePercent, 100)}%` }}
                            ></div>
                          </div>
                          <span className="font-bold text-[11px] text-slate-700">{c.usagePercent}%</span>
                        </div>
                      </td>
                      <td className="py-3 px-4 text-right font-black text-emerald-600">
                        {formatVndNumber((c.budgetUsed || 500000000) * 6.2)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}

      {/* ════════════════════════════════════════════════════════════════════════════════════
          TAB 3: CẤU HÌNH & CHỐNG GIAN LẬN VOUCHER
         ════════════════════════════════════════════════════════════════════════════════════ */}
      {activeMainTab === "anti_fraud" && (
        <div className="space-y-6">
          {/* Card: Các quy tắc phòng chống gian lận */}
          <div className="bg-white p-6 rounded-2xl border border-slate-200/80 shadow-2xs space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-slate-100">
              <div>
                <h3 className="text-base font-black text-slate-900 flex items-center gap-2">
                  <span>🛡️</span>
                  <span>Quy Tắc Phòng Chống Gian Lận Lạm Dụng Voucher</span>
                </h3>
                <p className="text-xs text-slate-500">
                  Hệ thống AI &amp; Rule Engine tự động phân tích hành vi để ngăn chặn đầu cơ mã và đặt phòng chéo
                </p>
              </div>
              <span className="text-xs font-bold px-3 py-1 bg-emerald-50 text-emerald-700 rounded-full border border-emerald-200 flex items-center gap-1.5">
                <span className="w-2 h-2 rounded-full bg-emerald-500 animate-pulse"></span>
                Đang Bảo Vệ Real-Time
              </span>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              {/* Quy tắc 1 */}
              <div className="p-4 rounded-xl border border-slate-200 bg-slate-50/50 flex items-start justify-between gap-3">
                <div className="space-y-1">
                  <div className="font-bold text-slate-900 text-xs flex items-center gap-2">
                    <span className="px-1.5 py-0.5 rounded bg-blue-100 text-blue-700 text-[10px]">Rule #1</span>
                    <span>1 Tài Khoản / 1 Thiết Bị Duy Nhất (Device Fingerprint)</span>
                  </div>
                  <p className="text-[11px] text-slate-500">
                    Khóa áp mã tự động nếu phát hiện nhiều tài khoản đăng nhập từ cùng một Device ID, MAC hoặc mạng IP bất thường.
                  </p>
                </div>
                <input
                  type="checkbox"
                  checked={ruleOneDevice}
                  onChange={(e) => {
                    setRuleOneDevice(e.target.checked);
                    toast.info(`Quy tắc Device Fingerprint: ${e.target.checked ? "Bật" : "Tắt"}`);
                  }}
                  className="w-4 h-4 text-blue-600 rounded cursor-pointer mt-1"
                />
              </div>

              {/* Quy tắc 2 */}
              <div className="p-4 rounded-xl border border-slate-200 bg-slate-50/50 flex items-start justify-between gap-3">
                <div className="space-y-1">
                  <div className="font-bold text-slate-900 text-xs flex items-center gap-2">
                    <span className="px-1.5 py-0.5 rounded bg-blue-100 text-blue-700 text-[10px]">Rule #2</span>
                    <span>Rate Limiting Token: Giới Hạn Tần Suất 24 Giờ</span>
                  </div>
                  <p className="text-[11px] text-slate-500">
                    Mỗi số điện thoại định danh chỉ được sử dụng tối đa 1 voucher toàn sàn trong vòng 24 giờ kể từ khi thanh toán thành công.
                  </p>
                </div>
                <input
                  type="checkbox"
                  checked={ruleRateLimit}
                  onChange={(e) => {
                    setRuleRateLimit(e.target.checked);
                    toast.info(`Quy tắc Rate Limiting 24h: ${e.target.checked ? "Bật" : "Tắt"}`);
                  }}
                  className="w-4 h-4 text-blue-600 rounded cursor-pointer mt-1"
                />
              </div>

              {/* Quy tắc 3 */}
              <div className="p-4 rounded-xl border border-slate-200 bg-slate-50/50 flex items-start justify-between gap-3">
                <div className="space-y-1">
                  <div className="font-bold text-slate-900 text-xs flex items-center gap-2">
                    <span className="px-1.5 py-0.5 rounded bg-blue-100 text-blue-700 text-[10px]">Rule #3</span>
                    <span>Tự Động Ngắt Kích Hoạt Khi Cán Mốc Ngân Sách</span>
                  </div>
                  <p className="text-[11px] text-slate-500">
                    Ngay khi ngân sách chiến dịch cán mốc 100% hoặc chạm ngưỡng cảnh báo, voucher sẽ tự động tạm ngắt để tránh bội chi.
                  </p>
                </div>
                <input
                  type="checkbox"
                  checked={ruleAutoHalt}
                  onChange={(e) => {
                    setRuleAutoHalt(e.target.checked);
                    toast.info(`Quy tắc Tự động ngắt: ${e.target.checked ? "Bật" : "Tắt"}`);
                  }}
                  className="w-4 h-4 text-blue-600 rounded cursor-pointer mt-1"
                />
              </div>

              {/* Quy tắc 4 */}
              <div className="p-4 rounded-xl border border-slate-200 bg-slate-50/50 flex items-start justify-between gap-3">
                <div className="space-y-1">
                  <div className="font-bold text-slate-900 text-xs flex items-center gap-2">
                    <span className="px-1.5 py-0.5 rounded bg-blue-100 text-blue-700 text-[10px]">Rule #4</span>
                    <span>Kiểm Soát Hủy Phòng &amp; Thu Hồi Mã Trợ Giá</span>
                  </div>
                  <p className="text-[11px] text-slate-500">
                    Khi khách hủy đơn đặt phòng, tiền hoàn lại chỉ tính trên số tiền thực trả sau khi trừ voucher, không hoàn tiền mặt cho giá trị khuyến mãi.
                  </p>
                </div>
                <input
                  type="checkbox"
                  checked={ruleRefundRevoke}
                  onChange={(e) => {
                    setRuleRefundRevoke(e.target.checked);
                    toast.info(`Quy tắc Thu hồi voucher khi hủy đơn: ${e.target.checked ? "Bật" : "Tắt"}`);
                  }}
                  className="w-4 h-4 text-blue-600 rounded cursor-pointer mt-1"
                />
              </div>
            </div>
          </div>

          {/* Card: Nhật ký hoạt động và lịch sử áp dụng voucher */}
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs overflow-hidden">
            <div className="p-4 border-b border-slate-100 flex items-center justify-between">
              <div>
                <h3 className="text-sm font-black text-slate-900 flex items-center gap-2">
                  <span>📜</span>
                  <span>Nhật Ký Giám Sát &amp; Phát Hiện Bất Thường Gần Nhất</span>
                </h3>
                <p className="text-xs text-slate-400">Ghi nhận các sự kiện áp dụng mã và cảnh báo rủi ro</p>
              </div>
              <span className="text-[11px] font-bold text-slate-500">4 sự kiện mới</span>
            </div>

            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-50 font-bold text-slate-500 uppercase text-[10px]">
                  <tr>
                    <th className="py-3 px-4">Thời Gian</th>
                    <th className="py-3 px-4">Mã Voucher</th>
                    <th className="py-3 px-4">Tài Khoản &amp; Thiết Bị</th>
                    <th className="py-3 px-4">Hành Động Hệ Thống</th>
                    <th className="py-3 px-4">Khấu Trừ</th>
                    <th className="py-3 px-4 text-center">Đánh Giá Rủi Ro</th>
                    <th className="py-3 px-4 text-right">Trạng Thái</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {ANTI_FRAUD_LOGS.map((log) => (
                    <tr key={log.id} className="hover:bg-slate-50/70">
                      <td className="py-3 px-4 font-mono text-slate-500 text-[11px]">{log.time}</td>
                      <td className="py-3 px-4 font-mono font-bold text-blue-700">{log.code}</td>
                      <td className="py-3 px-4">
                        <div className="font-bold text-slate-800">{log.customer}</div>
                        <div className="text-[10px] text-slate-400 font-mono">{log.device}</div>
                      </td>
                      <td className="py-3 px-4 text-slate-700">{log.action}</td>
                      <td className="py-3 px-4 font-bold text-rose-600">{log.discount}</td>
                      <td className="py-3 px-4 text-center">
                        <span
                          className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${
                            log.risk === "Rất cao"
                              ? "bg-rose-100 text-rose-800"
                              : log.risk === "Trung bình"
                              ? "bg-amber-100 text-amber-800"
                              : "bg-emerald-100 text-emerald-800"
                          }`}
                        >
                          {log.risk}
                        </span>
                      </td>
                      <td className="py-3 px-4 text-right">
                        <span
                          className={`font-bold ${
                            log.status === "Đã chặn" ? "text-rose-600" : "text-emerald-600"
                          }`}
                        >
                          {log.status}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}

      {/* ════════════════════════════════════════════════════════════════════════════════════
          MODAL WIZARD 5 BƯỚC: TẠO CHIẾN DỊCH VOUCHER TOÀN SÀN MỚI
         ════════════════════════════════════════════════════════════════════════════════════ */}
      {showCreateModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 sm:p-6 bg-slate-900/60 backdrop-blur-xs animate-in fade-in duration-150">
          <div className="bg-white w-full max-w-2xl max-h-[92vh] rounded-3xl shadow-2xl border border-slate-200 flex flex-col overflow-hidden animate-in zoom-in-95 duration-150">
            {/* Header Modal */}
            <div className="p-5 pb-3 border-b border-slate-100 flex items-start justify-between gap-4">
              <div className="flex items-center gap-3">
                <div className="w-10 h-10 rounded-2xl bg-blue-600 text-white flex items-center justify-center font-bold text-lg shrink-0 shadow-sm shadow-blue-500/20">
                  🎟️
                </div>
                <div>
                  <h2 className="text-lg font-black text-slate-900 tracking-tight">
                    Thiết Lập Chiến Dịch Khuyến Mãi Toàn Sàn
                  </h2>
                  <p className="text-xs text-slate-500 mt-0.5">
                    Bước {wizardStep} / 5:{" "}
                    {wizardStep === 1 && "Thông tin chiến dịch"}
                    {wizardStep === 2 && "Thiết lập ưu đãi & mức giảm"}
                    {wizardStep === 3 && "Phạm vi & Đối tượng áp dụng"}
                    {wizardStep === 4 && "Ngân sách, Thời gian hiệu lực & Điều kiện"}
                    {wizardStep === 5 && "Kiểm tra & Xem trước Voucher"}
                  </p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setShowCreateModal(false)}
                className="p-1.5 text-slate-400 hover:text-slate-600 rounded-lg hover:bg-slate-100"
              >
                ✕
              </button>
            </div>

            {/* Stepper Progress Bar */}
            <div className="px-6 pt-3 pb-1 border-b border-slate-100 bg-slate-50/50">
              <div className="flex items-center justify-between text-[11px] font-bold">
                {[
                  { step: 1, label: "1. Thông tin" },
                  { step: 2, label: "2. Ưu đãi" },
                  { step: 3, label: "3. Phạm vi" },
                  { step: 4, label: "4. Ngân sách & Ngày" },
                  { step: 5, label: "5. Xác nhận" },
                ].map((s) => (
                  <button
                    key={s.step}
                    type="button"
                    onClick={() => {
                      if (s.step < wizardStep) setWizardStep(s.step);
                    }}
                    className={`flex items-center gap-1.5 pb-2 border-b-2 transition-all ${
                      wizardStep === s.step
                        ? "border-blue-600 text-blue-700 font-black"
                        : wizardStep > s.step
                        ? "border-emerald-500 text-emerald-600"
                        : "border-transparent text-slate-400"
                    }`}
                  >
                    <span
                      className={`w-5 h-5 rounded-full flex items-center justify-center text-[10px] ${
                        wizardStep === s.step
                          ? "bg-blue-600 text-white"
                          : wizardStep > s.step
                          ? "bg-emerald-500 text-white"
                          : "bg-slate-200 text-slate-600"
                      }`}
                    >
                      {wizardStep > s.step ? "✓" : s.step}
                    </span>
                    <span>{s.label}</span>
                  </button>
                ))}
              </div>
            </div>

            {/* Form Body */}
            <form onSubmit={handleSubmitCampaign} className="flex-1 overflow-y-auto p-6 space-y-4 text-xs">
              {/* ── BƯỚC 1: THÔNG TIN CHIẾN DỊCH ── */}
              {wizardStep === 1 && (
                <div className="space-y-4">
                  <div className="space-y-1">
                    <label className="font-bold text-slate-700 block">
                      Tên Chiến Dịch Khuyến Mãi <span className="text-rose-500">*</span>
                    </label>
                    <input
                      type="text"
                      value={formName}
                      onChange={(e) => setFormName(e.target.value)}
                      placeholder="VD: Siêu Ưu Đãi Mùa Lễ Hội 2026 Toàn Sàn"
                      className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl font-bold text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
                      required
                    />
                    <span className="text-[10px] text-slate-400">Hiển thị trực tiếp cho khách hàng trên toàn bộ MeGo</span>
                  </div>

                  <div className="space-y-1">
                    <label className="font-bold text-slate-700 block">
                      Mã Voucher Áp Dụng <span className="text-rose-500">*</span>
                    </label>
                    <input
                      type="text"
                      value={formCode}
                      onChange={(e) => setFormCode(e.target.value.toUpperCase().replace(/\s+/g, ""))}
                      placeholder="VD: MEGOFEST2026"
                      className="w-full px-3.5 py-2.5 bg-blue-50/60 border border-blue-200 rounded-xl font-mono font-black text-blue-800 uppercase focus:outline-none focus:ring-2 focus:ring-blue-500/20"
                      required
                    />
                    <span className="text-[10px] text-slate-400">
                      Tự động viết hoa không dấu. Khách nhập mã này lúc thanh toán để trừ tiền.
                    </span>
                  </div>

                  <div className="space-y-1">
                    <label className="font-bold text-slate-700 block">Mô Tả Chương Trình &amp; Mục Tiêu</label>
                    <textarea
                      rows={3}
                      value={formDescription}
                      onChange={(e) => setFormDescription(e.target.value)}
                      placeholder="Mô tả tóm tắt đối tượng áp dụng, lý do kích cầu, ghi chú nội bộ phòng Marketing..."
                      className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
                    />
                  </div>
                </div>
              )}

              {/* ── BƯỚC 2: THIẾT LẬP ƯU ĐÃI ── */}
              {wizardStep === 2 && (
                <div className="space-y-4">
                  <div className="space-y-1.5">
                    <label className="font-bold text-slate-700 block">
                      Hình Thức Giảm Giá <span className="text-rose-500">*</span>
                    </label>
                    <div className="grid grid-cols-2 gap-3">
                      <label
                        className={`p-3 rounded-xl border cursor-pointer transition-all flex flex-col ${
                          formDiscountType === "percent"
                            ? "border-blue-600 bg-blue-50/50 text-blue-900 shadow-2xs font-bold"
                            : "border-slate-200 hover:bg-slate-50 text-slate-700"
                        }`}
                      >
                        <div className="flex items-center justify-between">
                          <span>Giảm theo phần trăm (%)</span>
                          <input
                            type="radio"
                            checked={formDiscountType === "percent"}
                            onChange={() => setFormDiscountType("percent")}
                            className="text-blue-600"
                          />
                        </div>
                        <span className="text-[10px] text-slate-500 mt-1 font-normal">
                          Khấu trừ % trên giá trị tiền phòng (có trần tối đa)
                        </span>
                      </label>

                      <label
                        className={`p-3 rounded-xl border cursor-pointer transition-all flex flex-col ${
                          formDiscountType === "fixed"
                            ? "border-blue-600 bg-blue-50/50 text-blue-900 shadow-2xs font-bold"
                            : "border-slate-200 hover:bg-slate-50 text-slate-700"
                        }`}
                      >
                        <div className="flex items-center justify-between">
                          <span>Giảm số tiền cố định (VND)</span>
                          <input
                            type="radio"
                            checked={formDiscountType === "fixed"}
                            onChange={() => setFormDiscountType("fixed")}
                            className="text-blue-600"
                          />
                        </div>
                        <span className="text-[10px] text-slate-500 mt-1 font-normal">
                          Trừ trực tiếp số tiền cố định trên tổng hóa đơn
                        </span>
                      </label>
                    </div>
                  </div>

                  {/* Giá trị giảm & Mức giảm tối đa */}
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div className="space-y-1">
                      <label className="font-bold text-slate-700 block">
                        {formDiscountType === "percent" ? "Phần Trăm Giảm (%)" : "Số Tiền Giảm (VND)"}{" "}
                        <span className="text-rose-500">*</span>
                      </label>
                      <input
                        type="text"
                        value={formValue}
                        onChange={(e) => setFormValue(e.target.value)}
                        placeholder={formDiscountType === "percent" ? "VD: 15 hoặc 20" : "VD: 250.000"}
                        className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl font-bold text-slate-900 placeholder:font-normal placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
                      />
                    </div>

                    <div className="space-y-1">
                      <label className="font-bold text-slate-700 block">
                        Mức Giảm Tối Đa (Trần Chiết Khấu){formDiscountType === "percent" && <span className="text-rose-500"> *</span>}
                      </label>
                      <input
                        type="text"
                        value={formMaxDiscount}
                        onChange={(e) => setFormMaxDiscount(e.target.value)}
                        placeholder="VD: 1.000.000"
                        className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl font-bold text-slate-900 placeholder:font-normal placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
                      />
                      <span className="text-[10px] text-slate-400">Bảo vệ quỹ sàn không bị vượt trần chi tiêu</span>
                    </div>
                  </div>

                  {/* Giá trị đơn tối thiểu & Số đêm */}
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div className="space-y-1">
                      <label className="font-bold text-slate-700 block">Giá Trị Đơn Hàng Tối Thiểu (VND)</label>
                      <input
                        type="text"
                        value={formMinOrder}
                        onChange={(e) => setFormMinOrder(e.target.value)}
                        placeholder="VD: 500.000 (để trống nếu không giới hạn)"
                        className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl font-bold text-slate-900 placeholder:font-normal placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
                      />
                      <span className="text-[10px] text-slate-400">Đơn phải đạt số tiền này mới được áp mã</span>
                    </div>

                    <div className="space-y-1">
                      <label className="font-bold text-slate-700 block">Số Đêm Lưu Trú Tối Thiểu</label>
                      <select
                        value={formMinNights}
                        onChange={(e) => setFormMinNights(Number(e.target.value))}
                        className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl font-bold text-slate-900 focus:outline-none"
                      >
                        <option value={1}>Từ 1 đêm trở lên (Mặc định)</option>
                        <option value={2}>Từ 2 đêm trở lên (Khuyến khích nghỉ dưỡng)</option>
                        <option value={3}>Từ 3 đêm trở lên (Long-stay)</option>
                      </select>
                    </div>
                  </div>
                </div>
              )}

              {/* ── BƯỚC 3: PHẠM VI ÁP DỤNG ── */}
              {wizardStep === 3 && (
                <div className="space-y-4">
                  <div className="space-y-1.5">
                    <label className="font-bold text-slate-700 block">Phạm Vi Cơ Sở Lưu Trú</label>
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                      {[
                        { key: "ALL", label: "Toàn bộ khách sạn trên MeGo (Tất cả)", desc: "Mọi khách sạn đối tác hợp lệ" },
                        { key: "RESORT", label: "Resort & Khách sạn 5 Sao", desc: "Dành cho phân khúc nghỉ dưỡng cao cấp" },
                        { key: "HOTEL", label: "Boutique & Khách sạn 3-4 Sao", desc: "Du lịch công tác & nội đô thành phố" },
                        { key: "HOMESTAY", label: "Homestay & Biệt thự Villa", desc: "Trải nghiệm văn hoá & nhóm gia đình" },
                      ].map((item) => (
                        <label
                          key={item.key}
                          className={`p-3 rounded-xl border cursor-pointer flex flex-col ${
                            formAccommodationType === item.key
                              ? "border-blue-600 bg-blue-50/50 text-blue-900 font-bold"
                              : "border-slate-200 hover:bg-slate-50 text-slate-700"
                          }`}
                        >
                          <div className="flex items-center justify-between">
                            <span>{item.label}</span>
                            <input
                              type="radio"
                              name="accType"
                              checked={formAccommodationType === item.key}
                              onChange={() => setFormAccommodationType(item.key)}
                              className="text-blue-600"
                            />
                          </div>
                          <span className="text-[10px] text-slate-500 font-normal mt-0.5">{item.desc}</span>
                        </label>
                      ))}
                    </div>
                  </div>

                  <div className="space-y-1.5">
                    <label className="font-bold text-slate-700 block">Nhóm Khách Hàng Mục Tiêu</label>
                    <div className="grid grid-cols-3 gap-2">
                      <label
                        className={`p-2.5 rounded-xl border cursor-pointer text-center ${
                          formTargetAudience === "ALL"
                            ? "border-blue-600 bg-blue-50/50 text-blue-900 font-bold"
                            : "border-slate-200 text-slate-700"
                        }`}
                      >
                        <input
                          type="radio"
                          className="sr-only"
                          checked={formTargetAudience === "ALL"}
                          onChange={() => setFormTargetAudience("ALL")}
                        />
                        <span>Tất cả khách hàng</span>
                      </label>

                      <label
                        className={`p-2.5 rounded-xl border cursor-pointer text-center ${
                          formTargetAudience === "VIP"
                            ? "border-blue-600 bg-blue-50/50 text-blue-900 font-bold"
                            : "border-slate-200 text-slate-700"
                        }`}
                      >
                        <input
                          type="radio"
                          className="sr-only"
                          checked={formTargetAudience === "VIP"}
                          onChange={() => setFormTargetAudience("VIP")}
                        />
                        <span>Hội viên VIP MeGo</span>
                      </label>

                      <label
                        className={`p-2.5 rounded-xl border cursor-pointer text-center ${
                          formTargetAudience === "NEW"
                            ? "border-blue-600 bg-blue-50/50 text-blue-900 font-bold"
                            : "border-slate-200 text-slate-700"
                        }`}
                      >
                        <input
                          type="radio"
                          className="sr-only"
                          checked={formTargetAudience === "NEW"}
                          onChange={() => setFormTargetAudience("NEW")}
                        />
                        <span>Khách đặt lần đầu</span>
                      </label>
                    </div>
                  </div>
                </div>
              )}

              {/* ── BƯỚC 4: NGÂN SÁCH, THỜI GIAN HIỆU LỰC VÀ ĐIỀU KIỆN ── */}
              {wizardStep === 4 && (
                <div className="space-y-4">
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div className="space-y-1">
                      <label className="font-bold text-slate-700 block">
                        Giới Hạn Lượt Sử Dụng Toàn Sàn <span className="text-rose-500">*</span>
                      </label>
                      <input
                        type="number"
                        value={formUsageLimit}
                        onChange={(e) => setFormUsageLimit(e.target.value)}
                        placeholder="VD: 20 hoặc 500"
                        className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl font-bold text-slate-900 placeholder:font-normal placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
                        required
                      />
                      <span className="text-[10px] text-slate-400">Tổng số lượt được phép phát hành toàn sàn</span>
                    </div>

                    <div className="space-y-1">
                      <div className="flex items-center justify-between">
                        <label className="font-bold text-slate-700 block">
                          Ngân Sách Sàn Dự Kiến
                        </label>
                        <span className="text-[10px] font-bold px-1.5 py-0.5 rounded bg-blue-50 text-blue-700 border border-blue-200">
                          Tự động tính
                        </span>
                      </div>
                      <input
                        type="text"
                        readOnly
                        value={estimatedBudget > 0 ? `${estimatedBudget.toLocaleString("vi-VN")} ₫` : ""}
                        placeholder="Nhập giới hạn lượt dùng để tự tính..."
                        className="w-full px-3.5 py-2.5 bg-blue-50/50 border border-blue-200/80 rounded-xl font-black text-blue-800 placeholder:font-normal placeholder:text-slate-400 focus:outline-none cursor-default"
                      />
                      <span className="text-[10px] text-slate-400">
                        {formDiscountType === "percent"
                          ? "Công thức: Mức giảm tối đa × 75% × Số lượt dùng"
                          : "Công thức: Số tiền giảm cố định × Số lượt dùng"}
                      </span>
                    </div>
                  </div>

                  {/* Thời gian hiệu lực khuyến mãi */}
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 pt-1 border-t border-slate-100">
                    <div className="space-y-1">
                      <label className="font-bold text-slate-700 block">
                        Ngày Bắt Đầu Khuyến Mãi <span className="text-rose-500">*</span>
                      </label>
                      <input
                        type="date"
                        value={formStartDate}
                        onChange={(e) => setFormStartDate(e.target.value)}
                        className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl font-bold text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
                        required
                      />
                      <span className="text-[10px] text-slate-400">Thời điểm mã bắt đầu có hiệu lực áp dụng</span>
                    </div>

                    <div className="space-y-1">
                      <label className="font-bold text-slate-700 block">
                        Ngày Kết Thúc Khuyến Mãi <span className="text-rose-500">*</span>
                      </label>
                      <input
                        type="date"
                        value={formEndDate}
                        min={formStartDate || undefined}
                        onChange={(e) => setFormEndDate(e.target.value)}
                        className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl font-bold text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
                        required
                      />
                      <span className="text-[10px] text-slate-400">Tự động hết hiệu lực sau ngày kết thúc</span>
                    </div>
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div className="space-y-1">
                      <label className="font-bold text-slate-700 block">Giới Hạn Lượt / Mỗi Tài Khoản</label>
                      <select
                        value={formLimitPerAccount}
                        onChange={(e) => setFormLimitPerAccount(Number(e.target.value))}
                        className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl font-bold text-slate-900 focus:outline-none"
                      >
                        <option value={1}>1 lượt / 1 khách hàng duy nhất (Khuyến nghị)</option>
                        <option value={2}>2 lượt / mỗi khách hàng</option>
                        <option value={3}>3 lượt / mỗi khách hàng</option>
                      </select>
                    </div>

                    <div className="space-y-1">
                      <label className="font-bold text-slate-700 block">Điều Kiện Kết Hợp Voucher</label>
                      <div className="pt-2 flex items-center gap-2">
                        <input
                          type="checkbox"
                          id="combineCheck"
                          checked={formAllowCombine}
                          onChange={(e) => setFormAllowCombine(e.target.checked)}
                          className="w-4 h-4 text-blue-600 rounded cursor-pointer"
                        />
                        <label htmlFor="combineCheck" className="text-xs text-slate-700 font-medium cursor-pointer">
                          Cho phép áp dụng song song với voucher riêng của khách sạn
                        </label>
                      </div>
                    </div>
                  </div>
                </div>
              )}

              {/* ── BƯỚC 5: THỜI GIAN VÀ XÁC NHẬN (VOUCHER PREVIEW CARD) ── */}
              {wizardStep === 5 && (
                <div className="space-y-5">
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div className="space-y-1">
                      <label className="font-bold text-slate-700 block">Ngày Bắt Đầu Áp Dụng</label>
                      <input
                        type="date"
                        value={formStartDate}
                        onChange={(e) => setFormStartDate(e.target.value)}
                        className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl font-bold text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
                        required
                      />
                    </div>

                    <div className="space-y-1">
                      <label className="font-bold text-slate-700 block">Ngày Kết Thúc Chiến Dịch</label>
                      <input
                        type="date"
                        value={formEndDate}
                        min={formStartDate || undefined}
                        onChange={(e) => setFormEndDate(e.target.value)}
                        className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl font-bold text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
                        required
                      />
                    </div>
                  </div>

                  {/* LIVE VOUCHER CARD PREVIEW */}
                  <div className="space-y-2">
                    <label className="font-bold text-slate-700 block">Bản Xem Trước Thẻ Voucher (Customer View)</label>
                    <div className="p-5 rounded-2xl bg-gradient-to-r from-blue-700 via-indigo-700 to-blue-900 text-white shadow-xl relative overflow-hidden flex flex-col sm:flex-row items-center justify-between gap-4">
                      {/* Left: Voucher details */}
                      <div className="space-y-2 flex-1">
                        <div className="flex items-center gap-2 flex-wrap">
                          <span className="px-2.5 py-0.5 rounded-full bg-white/20 backdrop-blur-xs text-[10px] font-black uppercase tracking-wider">
                            MeGo Platform Voucher
                          </span>
                          <span className="text-[10px] text-blue-200">
                            Hiệu lực:{" "}
                            {formStartDate ? new Date(formStartDate).toLocaleDateString("vi-VN") : "Hôm nay"} –{" "}
                            {formEndDate ? new Date(formEndDate).toLocaleDateString("vi-VN") : "Chưa chọn"}
                          </span>
                        </div>
                        <h4 className="text-lg font-black tracking-tight">{formName || "Tên Chiến Dịch Khuyến Mãi"}</h4>
                        <div className="text-2xl font-black text-amber-300">
                          {formDiscountType === "percent"
                            ? `GIẢM ${formValue || "0"}%`
                            : `GIẢM ${formValue || "0"} VND`}
                        </div>
                        <div className="text-[11px] text-blue-100 flex flex-wrap gap-x-3 gap-y-1">
                          <span>• Tối đa: {formMaxDiscount ? `${formMaxDiscount} đ` : "Không giới hạn"}</span>
                          <span>• Đơn tối thiểu: {formMinOrder ? `${formMinOrder} đ` : "Không giới hạn"}</span>
                          <span>• {formMinNights > 1 ? `Tối thiểu ${formMinNights} đêm` : "Không giới hạn đêm"}</span>
                        </div>
                      </div>

                      {/* Right: Code box */}
                      <div className="bg-white/10 backdrop-blur-md p-4 rounded-xl border border-white/20 text-center shrink-0 min-w-[150px]">
                        <span className="text-[10px] font-bold text-blue-200 uppercase tracking-widest block mb-1">
                          MÃ KHUYẾN MÃI
                        </span>
                        <span className="font-mono font-black text-base text-amber-300 tracking-wider">
                          {formCode || "MEGOVOUCHER"}
                        </span>
                        <span className="text-[10px] text-white/80 block mt-1.5">Áp dụng trực tiếp khi đặt phòng</span>
                      </div>

                      {/* Decorative circles */}
                      <div className="absolute -right-8 -bottom-8 w-32 h-32 bg-white/5 rounded-full blur-xl pointer-events-none"></div>
                    </div>
                  </div>

                  <div className="p-3 bg-emerald-50 rounded-xl border border-emerald-200 text-xs text-emerald-800 flex items-center gap-2">
                    <span className="text-base">✅</span>
                    <span>
                      Khi nhấn <strong>"Phát Hành &amp; Kích Hoạt"</strong>, voucher sẽ lập tức được lưu vào Database và
                      khách hàng có thể nhập mã này để được trừ tiền trực tiếp trên toàn sàn MeGo.
                    </span>
                  </div>
                </div>
              )}

              {/* Submit / Navigation Footer */}
              <div className="pt-4 border-t border-slate-100 flex items-center justify-between gap-2">
                {wizardStep > 1 ? (
                  <button
                    type="button"
                    onClick={() => setWizardStep(wizardStep - 1)}
                    className="px-4 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold rounded-xl transition-colors"
                  >
                    ← Quay lại
                  </button>
                ) : (
                  <div></div>
                )}

                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => setShowCreateModal(false)}
                    className="px-4 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold rounded-xl transition-colors"
                  >
                    Hủy bỏ
                  </button>

                  {wizardStep < 5 ? (
                    <button
                      type="button"
                      onClick={() => {
                        if (wizardStep === 1 && !formCode.trim()) {
                          toast.error("Vui lòng nhập mã voucher!");
                          return;
                        }
                        if (wizardStep === 1 && !formName.trim()) {
                          toast.error("Vui lòng nhập tên chiến dịch!");
                          return;
                        }
                        if (wizardStep === 2) {
                          const val = Number(formValue.replace(/[^0-9.]/g, ""));
                          if (!formValue.trim() || !val || val <= 0) {
                            toast.error(
                              formDiscountType === "percent"
                                ? "Vui lòng nhập phần trăm giảm giá hợp lệ!"
                                : "Vui lòng nhập số tiền giảm hợp lệ!"
                            );
                            return;
                          }
                          if (formDiscountType === "percent" && val > 100) {
                            toast.error("Phần trăm giảm giá tối đa là 100%!");
                            return;
                          }
                        }
                        if (wizardStep === 4) {
                          const limit = Number(formUsageLimit);
                          if (!formUsageLimit.trim() || !limit || limit <= 0) {
                            toast.error("Vui lòng nhập giới hạn lượt sử dụng!");
                            return;
                          }
                          if (!formStartDate || !formEndDate) {
                            toast.error("Vui lòng chọn ngày bắt đầu và ngày kết thúc khuyến mãi!");
                            return;
                          }
                          if (formEndDate < formStartDate) {
                            toast.error("Ngày kết thúc không được nhỏ hơn ngày bắt đầu!");
                            return;
                          }
                        }
                        setWizardStep(wizardStep + 1);
                      }}
                      className="px-5 py-2 bg-blue-600 hover:bg-blue-700 text-white font-bold rounded-xl shadow-sm shadow-blue-500/20 transition-colors cursor-pointer"
                    >
                      Tiếp tục →
                    </button>
                  ) : (
                    <button
                      type="submit"
                      disabled={isSubmitting}
                      className="px-5 py-2 bg-emerald-600 hover:bg-emerald-700 text-white font-bold rounded-xl shadow-sm shadow-emerald-500/20 transition-colors flex items-center gap-2"
                    >
                      {isSubmitting && (
                        <div className="w-3.5 h-3.5 border-2 border-white border-t-transparent rounded-full animate-spin"></div>
                      )}
                      <span>Phát Hành &amp; Kích Hoạt Chiến Dịch</span>
                    </button>
                  )}
                </div>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* ════════════════════════════════════════════════════════════════════════════════════
          DRAWER CHI TIẾT CHIẾN DỊCH KHUYẾN MÃI
         ════════════════════════════════════════════════════════════════════════════════════ */}
      {selectedCampaign && (
        <div className="fixed inset-0 z-50 flex items-center justify-end bg-slate-900/50 backdrop-blur-xs animate-in fade-in duration-150">
          <div className="bg-white w-full max-w-lg h-full shadow-2xl flex flex-col overflow-hidden animate-in slide-in-from-right duration-200">
            {/* Header Drawer */}
            <div className="p-5 border-b border-slate-100 flex items-center justify-between">
              <div className="flex items-center gap-2">
                <span className="font-mono font-black text-sm text-blue-700 bg-blue-50 px-2.5 py-1 rounded-lg border border-blue-200">
                  {selectedCampaign.code}
                </span>
                <span
                  className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${
                    selectedCampaign.status === "active"
                      ? "bg-emerald-100 text-emerald-800"
                      : "bg-amber-100 text-amber-800"
                  }`}
                >
                  {selectedCampaign.status === "active" ? "Đang hoạt động" : "Tạm dừng"}
                </span>
              </div>
              <button
                type="button"
                onClick={() => setSelectedCampaign(null)}
                className="p-1.5 text-slate-400 hover:text-slate-600 rounded-lg hover:bg-slate-100"
              >
                ✕
              </button>
            </div>

            {/* Content Drawer */}
            <div className="flex-1 overflow-y-auto p-5 space-y-5 text-xs">
              <div>
                <h3 className="text-base font-black text-slate-900">{selectedCampaign.name}</h3>
                <p className="text-xs text-slate-500 mt-1">{selectedCampaign.description || "Chiến dịch toàn sàn MeGo"}</p>
              </div>

              {/* Thông số ưu đãi */}
              <div className="p-4 rounded-2xl bg-blue-50/60 border border-blue-200 space-y-2">
                <div className="flex items-center justify-between">
                  <span className="text-slate-500 font-medium">Mức giảm:</span>
                  <span className="font-black text-blue-700 text-base">{selectedCampaign.discountDisplay}</span>
                </div>
                <div className="flex items-center justify-between">
                  <span className="text-slate-500 font-medium">Giảm tối đa:</span>
                  <span className="font-bold text-slate-900">{selectedCampaign.discountMaxDisplay}</span>
                </div>
                <div className="flex items-center justify-between">
                  <span className="text-slate-500 font-medium">Đơn hàng tối thiểu:</span>
                  <span className="font-bold text-slate-900">{selectedCampaign.minSpendDisplay}</span>
                </div>
                <div className="flex items-center justify-between">
                  <span className="text-slate-500 font-medium">Số đêm tối thiểu:</span>
                  <span className="font-bold text-slate-900">{selectedCampaign.minNights || 1} đêm</span>
                </div>
              </div>

              {/* Tiến độ sử dụng */}
              <div className="space-y-2">
                <div className="flex items-center justify-between font-bold text-slate-800">
                  <span>Tiến độ hấp thụ lượt dùng</span>
                  <span className="text-blue-600">{selectedCampaign.usagePercent}%</span>
                </div>
                <div className="w-full h-2.5 bg-slate-100 rounded-full overflow-hidden">
                  <div
                    className="bg-blue-600 h-full rounded-full"
                    style={{ width: `${Math.min(selectedCampaign.usagePercent, 100)}%` }}
                  ></div>
                </div>
                <div className="flex items-center justify-between text-[11px] text-slate-500">
                  <span>Đã dùng: {selectedCampaign.usageCount.toLocaleString("vi-VN")} lượt</span>
                  <span>Giới hạn: {selectedCampaign.usageLimit.toLocaleString("vi-VN")} lượt</span>
                </div>
              </div>

              {/* Ngân sách */}
              <div className="p-4 rounded-2xl bg-slate-50 border border-slate-200 space-y-2">
                <div className="font-bold text-slate-900 text-xs">Quản Trị Ngân Sách MeGo</div>
                <div className="flex items-center justify-between">
                  <span className="text-slate-500">Ngân sách đã giải ngân:</span>
                  <span className="font-black text-slate-900">{selectedCampaign.budgetUsedDisplay}</span>
                </div>
                <div className="flex items-center justify-between">
                  <span className="text-slate-500">Tổng ngân sách được duyệt:</span>
                  <span className="font-bold text-slate-700">{selectedCampaign.budgetTotalDisplay}</span>
                </div>
              </div>

              {/* Thời hạn */}
              <div className="space-y-1">
                <span className="font-bold text-slate-800 block">Thời Gian Diễn Ra:</span>
                <div className="text-slate-600">
                  Từ ngày <strong>{selectedCampaign.startDate || "12/11/2026"}</strong> đến ngày{" "}
                  <strong>{selectedCampaign.endDate || "16/01/2027"}</strong>
                </div>
              </div>
            </div>

            {/* Footer Drawer */}
            <div className="p-4 border-t border-slate-100 flex items-center justify-between gap-2">
              <button
                type="button"
                onClick={() => handleDeleteCampaign(selectedCampaign)}
                className="px-3.5 py-2 text-rose-600 hover:bg-rose-50 rounded-xl font-bold transition-colors"
              >
                Xóa Chiến Dịch
              </button>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => setSelectedCampaign(null)}
                  className="px-4 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold rounded-xl"
                >
                  Đóng
                </button>
                <button
                  type="button"
                  onClick={() => {
                    handleToggleStatus(selectedCampaign);
                    setSelectedCampaign(null);
                  }}
                  className={`px-4 py-2 rounded-xl font-bold text-white transition-colors ${
                    selectedCampaign.status === "active"
                      ? "bg-amber-600 hover:bg-amber-700"
                      : "bg-emerald-600 hover:bg-emerald-700"
                  }`}
                >
                  {selectedCampaign.status === "active" ? "Tạm dừng" : "Kích hoạt"}
                </button>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default AdminPromotionsPage;
