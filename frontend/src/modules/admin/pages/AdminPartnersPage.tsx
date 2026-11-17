import React, { useState, useEffect, useMemo } from "react";
import adminApi from "../services/adminApi";
import { toast } from "react-toastify";

// ── Types ────────────────────────────────────────────────────────────────────

export type PartnerOnboardingStatus =
  | "PENDING"
  | "VERIFYING"
  | "NEEDS_REVISION"
  | "APPROVED"
  | "REJECTED";

export type DocVerifyStatus = "UNCHECKED" | "VALID" | "INVALID" | "NEEDS_REVISION";

export type NavItemStatus = "UNCHECKED" | "IN_PROGRESS" | "COMPLETED" | "HAS_ISSUES";

export type ChecklistStatus = "UNCHECKED" | "VALID" | "INVALID";

export interface DocumentItem {
  id: string;
  category: string;
  title: string;
  filename: string;
  size: string;
  fileFormat: "PDF" | "JPG" | "PNG";
  uploadedAt: string;
  status: DocVerifyStatus;
  required: boolean;
  adminNote: string;
  url: string;
}

export interface HistoryItem {
  id: string;
  timestamp: string;
  actorName: string;
  actorRole: string;
  action: string;
  previousStatus?: string;
  newStatus: string;
  note?: string;
  reason?: string;
}

export interface PartnerApplicationRecord {
  id: string;
  code: string;
  hotelName: string;
  companyName: string;
  businessType: string; // Doanh nghiệp, Hộ kinh doanh, Cá nhân kinh doanh
  category: string;
  repName: string;
  taxCode: string;
  idCardNumber: string;
  idCardDate: string;
  idCardIssuePlace: string;
  phone: string;
  email: string;
  address: string;
  province: string;
  roomCount: number;
  website: string;
  establishedDate: string;
  bankAccount: string;
  bankName: string;
  bankAccountOwner: string;
  bankBranch: string;
  payoutCycle: string;
  commissionRate: number;
  assignedAdmin: string;
  legalScore: number;
  legalCount: string;
  submittedAt: string;
  slaDueAt: string;
  slaHoursLeft: number;
  isOverdue: boolean;
  status: PartnerOnboardingStatus;
  statusLabel: string;
  statusBadgeColor: string;
  warningText?: string;
  rejectReason?: string;
  documents: DocumentItem[];
  history: HistoryItem[];
}

type DetailSectionKey =
  | "overview"
  | "business"
  | "representative"
  | "bank"
  | "legal"
  | "history";

interface VerificationChecklistCriterion {
  key: string;
  label: string;
  description: string;
  required: boolean;
  sectionTarget: DetailSectionKey;
}

const CHECKLIST_CRITERIA: VerificationChecklistCriterion[] = [
  {
    key: "business_info",
    label: "Thông tin doanh nghiệp & MST",
    description: "Tên pháp nhân, mã số thuế và trụ sở chính đối chiếu hợp lệ với Cổng thông tin quốc gia.",
    required: true,
    sectionTarget: "business",
  },
  {
    key: "representative_id",
    label: "Định danh người đại diện & CCCD",
    description: "Họ tên, ngày cấp và 2 mặt CCCD/Hộ chiếu người đại diện hợp pháp rõ nét, không tẩy xóa.",
    required: true,
    sectionTarget: "representative",
  },
  {
    key: "bank_account",
    label: "Tài khoản ngân hàng & Đối soát",
    description: "Tên chủ tài khoản khớp với tên doanh nghiệp hoặc người đại diện, ngân hàng hợp lệ.",
    required: true,
    sectionTarget: "bank",
  },
  {
    key: "legal_docs",
    label: "Hồ sơ pháp lý & Giấy phép PCCC",
    description: "GPKD và Biên bản kiểm tra an toàn PCCC còn hiệu lực theo quy định pháp luật hiện hành.",
    required: true,
    sectionTarget: "legal",
  },
];

const REVISION_DOC_OPTIONS = [
  "Giấy chứng nhận đăng ký kinh doanh (GPKD) còn hiệu lực",
  "Ảnh chụp CCCD / Hộ chiếu người đại diện (mặt trước rõ góc)",
  "Ảnh chụp CCCD / Hộ chiếu người đại diện (mặt sau rõ chip)",
  "Biên bản nghiệm thu & Giấy chứng nhận đủ điều kiện PCCC",
  "Giấy xác nhận thông tin tài khoản ngân hàng thụ hưởng",
  "Giấy chứng nhận đăng ký mã số thuế doanh nghiệp",
];

const REJECTION_PRESET_REASONS = [
  "Mã số thuế không tồn tại hoặc doanh nghiệp đã giải thể / ngừng hoạt động",
  "Tài liệu pháp lý (GPKD / PCCC) có dấu hiệu chỉnh sửa, cắt ghép hoặc giả mạo",
  "Thông tin người đại diện pháp luật không trùng khớp với hồ sơ đăng ký doanh nghiệp",
  "Cơ sở không đủ điều kiện an toàn phòng cháy chữa cháy để kinh doanh lưu trú",
  "Đối tác vi phạm chính sách hợp tác hoặc gian lận trên nền tảng MeGo",
];

// ── Fallback Rich Mock Data ─────────────────────────────────────────────────

const FALLBACK_APPLICATIONS: PartnerApplicationRecord[] = [
  {
    id: "1",
    code: "#PRQ-2026-0891",
    hotelName: "Grand Ocean Luxury Resort & Villas Phú Quốc",
    companyName: "Công ty TNHH Đầu tư & Du lịch Biển Xanh Phú Quốc",
    businessType: "Doanh nghiệp",
    category: "Resort nghỉ dưỡng 5 sao",
    repName: "Lê Thanh Hùng",
    taxCode: "0314892182",
    idCardNumber: "040089123456",
    idCardDate: "12/04/2021",
    idCardIssuePlace: "Cục Cảnh sát QLHC về TTXH",
    phone: "0918 234 567",
    email: "contact@grandoceanphuquoc.vn",
    address: "Bãi Trường, Xã Dương Tơ, TP. Phú Quốc, Tỉnh Kiên Giang",
    province: "Phú Quốc - Kiên Giang",
    roomCount: 120,
    website: "grandoceanphuquoc.vn",
    establishedDate: "18/06/2018",
    bankAccount: "0071000989999",
    bankName: "Vietcombank - CN Phú Quốc",
    bankAccountOwner: "CTY TNHH DAU TU VA DU LICH BIEN XANH PHU QUOC",
    bankBranch: "Chi nhánh Phú Quốc",
    payoutCycle: "Hàng tuần (Thứ 2)",
    commissionRate: 15.0,
    assignedAdmin: "Vũ Hoàng Nam (Super Admin)",
    legalScore: 100,
    legalCount: "4/4 tài liệu",
    submittedAt: "2026-11-17 08:30",
    slaDueAt: "2026-11-18 08:30",
    slaHoursLeft: 16,
    isOverdue: false,
    status: "PENDING",
    statusLabel: "Chờ thẩm định",
    statusBadgeColor: "bg-blue-50 text-blue-700 border-blue-200",
    documents: [
      {
        id: "DOC-1-1",
        category: "BUSINESS_LICENSE",
        title: "Giấy chứng nhận đăng ký kinh doanh (GPKD)",
        filename: "GPKD_BienXanh_PhuQuoc_0314892182.pdf",
        size: "2.8 MB",
        fileFormat: "PDF",
        uploadedAt: "2026-11-17 08:15",
        status: "VALID",
        required: true,
        adminNote: "Đã đối chiếu trên Cổng thông tin quốc gia về đăng ký doanh nghiệp.",
        url: "https://images.unsplash.com/photo-1554224155-6726b3ff858f?w=1000&auto=format&fit=crop&q=80",
      },
      {
        id: "DOC-1-2",
        category: "ID_FRONT",
        title: "CCCD người đại diện pháp luật (Mặt trước)",
        filename: "CCCD_LeThanhHung_MatTruoc.jpg",
        size: "1.4 MB",
        fileFormat: "JPG",
        uploadedAt: "2026-11-17 08:18",
        status: "VALID",
        required: true,
        adminNote: "Rõ nét 4 góc, đầy đủ họ tên và số định danh cá nhân.",
        url: "https://images.unsplash.com/photo-1589829545856-d10d557cf95f?w=1000&auto=format&fit=crop&q=80",
      },
      {
        id: "DOC-1-3",
        category: "ID_BACK",
        title: "CCCD người đại diện pháp luật (Mặt sau)",
        filename: "CCCD_LeThanhHung_MatSau.jpg",
        size: "1.5 MB",
        fileFormat: "JPG",
        uploadedAt: "2026-11-17 08:19",
        status: "VALID",
        required: true,
        adminNote: "Chip điện tử và đặc điểm nhận dạng nguyên vẹn.",
        url: "https://images.unsplash.com/photo-1589829545856-d10d557cf95f?w=1000&auto=format&fit=crop&q=80",
      },
      {
        id: "DOC-1-4",
        category: "FIRE_SAFETY",
        title: "Biên bản nghiệm thu & Giấy chứng nhận PCCC",
        filename: "NghiemThu_PCCC_GrandOcean_2026.pdf",
        size: "3.2 MB",
        fileFormat: "PDF",
        uploadedAt: "2026-11-17 08:22",
        status: "UNCHECKED",
        required: true,
        adminNote: "Cần đối chiếu số hiệu quyết định của Phòng Cảnh sát PCCC Kiên Giang.",
        url: "https://images.unsplash.com/photo-1568667256549-094345857637?w=1000&auto=format&fit=crop&q=80",
      },
    ],
    history: [
      {
        id: "HIST-1",
        timestamp: "2026-11-17 08:30",
        actorName: "Lê Thanh Hùng (Partner)",
        actorRole: "PARTNER",
        action: "Nộp hồ sơ đăng ký đối tác mới",
        newStatus: "PENDING",
        note: "Đã hoàn tất khai báo 4 bước và tải lên đầy đủ 4/4 tài liệu bắt buộc.",
      },
    ],
  },
  {
    id: "2",
    code: "#PRQ-2026-0887",
    hotelName: "Danang Riverside Boutique Hotel",
    companyName: "Công ty CP Dịch Vụ Du Lịch Sông Hàn Đà Nẵng",
    businessType: "Doanh nghiệp",
    category: "Khách sạn 4 sao ven sông",
    repName: "Nguyễn Mai Chi",
    taxCode: "0401827491",
    idCardNumber: "048192004567",
    idCardDate: "20/05/2022",
    idCardIssuePlace: "Cục Cảnh sát QLHC về TTXH",
    phone: "0905 889 912",
    email: "gm@danangriverside.com",
    address: "45 Trần Hưng Đạo, Phường An Hải Tây, Quận Sơn Trà, Đà Nẵng",
    province: "Đà Nẵng",
    roomCount: 54,
    website: "danangriverside.com",
    establishedDate: "10/02/2019",
    bankAccount: "19034827165012",
    bankName: "Techcombank - CN Đà Nẵng",
    bankAccountOwner: "CTY CP DICH VU DU LICH SONG HAN",
    bankBranch: "Chi nhánh Đà Nẵng",
    payoutCycle: "Hàng tuần (Thứ 2)",
    commissionRate: 14.0,
    assignedAdmin: "Vũ Hoàng Nam (Super Admin)",
    legalScore: 100,
    legalCount: "4/4 tài liệu",
    submittedAt: "2026-11-16 14:00",
    slaDueAt: "2026-11-17 14:00",
    slaHoursLeft: -2,
    isOverdue: true,
    status: "PENDING",
    statusLabel: "Chờ thẩm định",
    statusBadgeColor: "bg-blue-50 text-blue-700 border-blue-200",
    documents: [
      {
        id: "DOC-2-1",
        category: "BUSINESS_LICENSE",
        title: "Giấy chứng nhận đăng ký kinh doanh (GPKD)",
        filename: "GPKD_SongHan_0401827491.pdf",
        size: "2.1 MB",
        fileFormat: "PDF",
        uploadedAt: "2026-11-16 13:45",
        status: "VALID",
        required: true,
        adminNote: "Hợp lệ.",
        url: "https://images.unsplash.com/photo-1554224155-6726b3ff858f?w=1000&auto=format&fit=crop&q=80",
      },
      {
        id: "DOC-2-2",
        category: "ID_FRONT",
        title: "CCCD người đại diện (Mặt trước)",
        filename: "CCCD_NguyenMaiChi_Truoc.jpg",
        size: "1.2 MB",
        fileFormat: "JPG",
        uploadedAt: "2026-11-16 13:50",
        status: "VALID",
        required: true,
        adminNote: "Hợp lệ.",
        url: "https://images.unsplash.com/photo-1589829545856-d10d557cf95f?w=1000&auto=format&fit=crop&q=80",
      },
      {
        id: "DOC-2-3",
        category: "ID_BACK",
        title: "CCCD người đại diện (Mặt sau)",
        filename: "CCCD_NguyenMaiChi_Sau.jpg",
        size: "1.1 MB",
        fileFormat: "JPG",
        uploadedAt: "2026-11-16 13:51",
        status: "VALID",
        required: true,
        adminNote: "Hợp lệ.",
        url: "https://images.unsplash.com/photo-1589829545856-d10d557cf95f?w=1000&auto=format&fit=crop&q=80",
      },
      {
        id: "DOC-2-4",
        category: "FIRE_SAFETY",
        title: "Giấy chứng nhận đủ điều kiện PCCC",
        filename: "PCCC_DanangRiverside.pdf",
        size: "1.9 MB",
        fileFormat: "PDF",
        uploadedAt: "2026-11-16 13:55",
        status: "VALID",
        required: true,
        adminNote: "Hợp lệ.",
        url: "https://images.unsplash.com/photo-1568667256549-094345857637?w=1000&auto=format&fit=crop&q=80",
      },
    ],
    history: [
      {
        id: "HIST-2-1",
        timestamp: "2026-11-16 14:00",
        actorName: "Nguyễn Mai Chi (Partner)",
        actorRole: "PARTNER",
        action: "Nộp hồ sơ đăng ký đối tác mới",
        newStatus: "PENDING",
      },
    ],
  },
  {
    id: "3",
    code: "#PRQ-2026-0882",
    hotelName: "Sapa Misty Valley Eco Homestay & Spa",
    companyName: "Hộ Kinh Doanh Du Lịch Bản Mây Sa Pa",
    businessType: "Hộ kinh doanh",
    category: "Homestay & Bungalow núi rừng",
    repName: "Hoàng Thị Mai",
    taxCode: "8271649201",
    idCardNumber: "010185002934",
    idCardDate: "10/11/2020",
    idCardIssuePlace: "Cục Cảnh sát QLHC về TTXH",
    phone: "0944 555 777",
    email: "sapamistyvalley@gmail.com",
    address: "Bản Cát Cát, Xã San Sả Hồ, Thị xã Sa Pa, Tỉnh Lào Cai",
    province: "Sa Pa - Lào Cai",
    roomCount: 22,
    website: "sapamistyvalley.vn",
    establishedDate: "05/04/2021",
    bankAccount: "1028374659",
    bankName: "VietinBank - CN Sa Pa",
    bankAccountOwner: "HOANG THI MAI",
    bankBranch: "Chi nhánh Sa Pa",
    payoutCycle: "Hàng tháng (Ngày 05)",
    commissionRate: 12.0,
    assignedAdmin: "Vũ Hoàng Nam (Super Admin)",
    legalScore: 75,
    legalCount: "3/4 tài liệu",
    submittedAt: "2026-11-15 10:30",
    slaDueAt: "2026-11-16 10:30",
    slaHoursLeft: -26,
    isOverdue: false,
    status: "NEEDS_REVISION",
    statusLabel: "Yêu cầu bổ sung",
    statusBadgeColor: "bg-amber-50 text-amber-700 border-amber-200",
    rejectReason: "Yêu cầu bổ sung tài liệu: Giấy chứng nhận đủ điều kiện PCCC cấp mới năm 2026.",
    warningText: "Hồ sơ đang chờ đối tác tải lại Biên bản kiểm tra PCCC năm 2026 có dấu đỏ.",
    documents: [
      {
        id: "DOC-3-1",
        category: "BUSINESS_LICENSE",
        title: "Giấy chứng nhận đăng ký hộ kinh doanh",
        filename: "GPKD_HoKinhDoanh_BanMay.pdf",
        size: "1.8 MB",
        fileFormat: "PDF",
        uploadedAt: "2026-11-15 10:15",
        status: "VALID",
        required: true,
        adminNote: "Hợp lệ.",
        url: "https://images.unsplash.com/photo-1554224155-6726b3ff858f?w=1000&auto=format&fit=crop&q=80",
      },
      {
        id: "DOC-3-2",
        category: "ID_FRONT",
        title: "CCCD người đại diện (Mặt trước)",
        filename: "CCCD_HoangThiMai_Truoc.jpg",
        size: "1.2 MB",
        fileFormat: "JPG",
        uploadedAt: "2026-11-15 10:18",
        status: "VALID",
        required: true,
        adminNote: "Hợp lệ.",
        url: "https://images.unsplash.com/photo-1589829545856-d10d557cf95f?w=1000&auto=format&fit=crop&q=80",
      },
      {
        id: "DOC-3-3",
        category: "ID_BACK",
        title: "CCCD người đại diện (Mặt sau)",
        filename: "CCCD_HoangThiMai_Sau.jpg",
        size: "1.3 MB",
        fileFormat: "JPG",
        uploadedAt: "2026-11-15 10:19",
        status: "VALID",
        required: true,
        adminNote: "Hợp lệ.",
        url: "https://images.unsplash.com/photo-1589829545856-d10d557cf95f?w=1000&auto=format&fit=crop&q=80",
      },
      {
        id: "DOC-3-4",
        category: "FIRE_SAFETY",
        title: "Biên bản nghiệm thu & Hồ sơ PCCC",
        filename: "PCCC_BanMay_HetHan2024.pdf",
        size: "2.4 MB",
        fileFormat: "PDF",
        uploadedAt: "2026-11-15 10:22",
        status: "NEEDS_REVISION",
        required: true,
        adminNote: "Biên bản PCCC đã hết hạn năm 2024. Đề nghị bổ sung biên bản mới nhất năm 2026.",
        url: "https://images.unsplash.com/photo-1568667256549-094345857637?w=1000&auto=format&fit=crop&q=80",
      },
    ],
    history: [
      {
        id: "HIST-3-1",
        timestamp: "2026-11-15 10:30",
        actorName: "Hoàng Thị Mai (Partner)",
        actorRole: "PARTNER",
        action: "Nộp hồ sơ đăng ký đối tác mới",
        newStatus: "PENDING",
      },
      {
        id: "HIST-3-2",
        timestamp: "2026-11-16 09:15",
        actorName: "Vũ Hoàng Nam (Super Admin)",
        actorRole: "ADMIN",
        action: "Yêu cầu bổ sung tài liệu (NEEDS_REVISION)",
        previousStatus: "PENDING",
        newStatus: "NEEDS_REVISION",
        note: "Biên bản PCCC năm 2024 đã hết hạn, cần cấp đổi biên bản nghiệm thu mới năm 2026.",
      },
    ],
  },
  {
    id: "4",
    code: "#PRQ-2026-0860",
    hotelName: "Grand Sunrise Boutique Hotel Da Nang",
    companyName: "Công ty Cổ phần Khách Sạn Ánh Dương Đà Nẵng",
    businessType: "Doanh nghiệp",
    category: "Khách sạn 5 sao biển Mỹ Khê",
    repName: "Trần Minh Khoa",
    taxCode: "0401992831",
    idCardNumber: "048088001234",
    idCardDate: "15/09/2019",
    idCardIssuePlace: "Cục Cảnh sát QLHC về TTXH",
    phone: "0905 678 910",
    email: "partner@sunrise-danang.vn",
    address: "28 Võ Văn Kiệt, Phường Phước Mỹ, Quận Sơn Trà, Đà Nẵng",
    province: "Đà Nẵng",
    roomCount: 96,
    website: "grandsunrisedanang.com",
    establishedDate: "12/12/2017",
    bankAccount: "0041000889911",
    bankName: "Vietcombank - CN Nam Đà Nẵng",
    bankAccountOwner: "CTY CP KHACH SAN ANH DUONG DA NANG",
    bankBranch: "Chi nhánh Nam Đà Nẵng",
    payoutCycle: "Hàng tuần (Thứ 2)",
    commissionRate: 15.0,
    assignedAdmin: "Vũ Hoàng Nam (Super Admin)",
    legalScore: 100,
    legalCount: "4/4 tài liệu",
    submittedAt: "2026-11-02 09:00",
    slaDueAt: "2026-11-03 09:00",
    slaHoursLeft: -340,
    isOverdue: false,
    status: "APPROVED",
    statusLabel: "Đã phê duyệt",
    statusBadgeColor: "bg-emerald-50 text-emerald-700 border-emerald-200",
    documents: [
      {
        id: "DOC-4-1",
        category: "BUSINESS_LICENSE",
        title: "Giấy chứng nhận đăng ký kinh doanh (GPKD)",
        filename: "GPKD_AnhDuong_0401992831.pdf",
        size: "3.4 MB",
        fileFormat: "PDF",
        uploadedAt: "2026-11-02 08:45",
        status: "VALID",
        required: true,
        adminNote: "Hợp lệ.",
        url: "https://images.unsplash.com/photo-1554224155-6726b3ff858f?w=1000&auto=format&fit=crop&q=80",
      },
      {
        id: "DOC-4-2",
        category: "ID_FRONT",
        title: "CCCD người đại diện (Mặt trước)",
        filename: "CCCD_TranMinhKhoa_Truoc.jpg",
        size: "1.4 MB",
        fileFormat: "JPG",
        uploadedAt: "2026-11-02 08:50",
        status: "VALID",
        required: true,
        adminNote: "Hợp lệ.",
        url: "https://images.unsplash.com/photo-1589829545856-d10d557cf95f?w=1000&auto=format&fit=crop&q=80",
      },
      {
        id: "DOC-4-3",
        category: "ID_BACK",
        title: "CCCD người đại diện (Mặt sau)",
        filename: "CCCD_TranMinhKhoa_Sau.jpg",
        size: "1.3 MB",
        fileFormat: "JPG",
        uploadedAt: "2026-11-02 08:51",
        status: "VALID",
        required: true,
        adminNote: "Hợp lệ.",
        url: "https://images.unsplash.com/photo-1589829545856-d10d557cf95f?w=1000&auto=format&fit=crop&q=80",
      },
      {
        id: "DOC-4-4",
        category: "FIRE_SAFETY",
        title: "Biên bản nghiệm thu PCCC cơ sở lưu trú 5 sao",
        filename: "NghiemThu_PCCC_GrandSunrise.pdf",
        size: "4.1 MB",
        fileFormat: "PDF",
        uploadedAt: "2026-11-02 08:55",
        status: "VALID",
        required: true,
        adminNote: "Đạt chuẩn an toàn PCCC cấp độ 1.",
        url: "https://images.unsplash.com/photo-1568667256549-094345857637?w=1000&auto=format&fit=crop&q=80",
      },
    ],
    history: [
      {
        id: "HIST-4-1",
        timestamp: "2026-11-02 09:00",
        actorName: "Trần Minh Khoa (Partner)",
        actorRole: "PARTNER",
        action: "Nộp hồ sơ đăng ký đối tác mới",
        newStatus: "PENDING",
      },
      {
        id: "HIST-4-2",
        timestamp: "2026-11-03 14:20",
        actorName: "Vũ Hoàng Nam (Super Admin)",
        actorRole: "ADMIN",
        action: "Phê duyệt hồ sơ đối tác (APPROVED)",
        previousStatus: "PENDING",
        newStatus: "APPROVED",
        note: "Hồ sơ đối tác đạt chuẩn, kích hoạt quyền tạo khách sạn và nhận thanh toán tự động.",
      },
    ],
  },
  {
    id: "5",
    code: "#PRQ-2026-0851",
    hotelName: "Ha Long Pearl Bay Hotel & Marina",
    companyName: "Công ty TNHH Du thuyền & Khách sạn Vịnh Hạ Long",
    businessType: "Doanh nghiệp",
    category: "Khách sạn 3 sao",
    repName: "Trương Văn Phát",
    taxCode: "5701445566",
    idCardNumber: "022079001928",
    idCardDate: "05/06/2018",
    idCardIssuePlace: "Công an Tỉnh Quảng Ninh",
    phone: "0966 778 899",
    email: "halongpearl@hotel.vn",
    address: "Đường Hạ Long, Phường Bãi Cháy, TP. Hạ Long, Quảng Ninh",
    province: "Hạ Long - Quảng Ninh",
    roomCount: 40,
    website: "halongpearlbay.com",
    establishedDate: "15/08/2016",
    bankAccount: "4401000889900",
    bankName: "BIDV - CN Quảng Ninh",
    bankAccountOwner: "CTY TNHH DU THUYEN VA KS VINH HA LONG",
    bankBranch: "Chi nhánh Quảng Ninh",
    payoutCycle: "Hàng tuần (Thứ 2)",
    commissionRate: 15.0,
    assignedAdmin: "Vũ Hoàng Nam (Super Admin)",
    legalScore: 50,
    legalCount: "2/4 tài liệu",
    submittedAt: "2026-10-28 11:20",
    slaDueAt: "2026-10-29 11:20",
    slaHoursLeft: -460,
    isOverdue: false,
    status: "REJECTED",
    statusLabel: "Đã từ chối",
    statusBadgeColor: "bg-rose-50 text-rose-700 border-rose-200",
    rejectReason: "Mã số thuế không tồn tại trên cổng thông tin quốc gia và ảnh chụp giấy phép kinh doanh bị mờ.",
    warningText: "Hồ sơ đã bị từ chối do không chứng minh được tư cách pháp nhân hợp pháp.",
    documents: [
      {
        id: "DOC-5-1",
        category: "BUSINESS_LICENSE",
        title: "Giấy chứng nhận đăng ký kinh doanh (GPKD)",
        filename: "GPKD_HaLongPearl_Mo.jpg",
        size: "0.8 MB",
        fileFormat: "JPG",
        uploadedAt: "2026-10-28 11:00",
        status: "INVALID",
        required: true,
        adminNote: "Ảnh mờ, mất góc và mã số thuế không tra cứu được trên Cổng thông tin quốc gia.",
        url: "https://images.unsplash.com/photo-1554224155-6726b3ff858f?w=1000&auto=format&fit=crop&q=80",
      },
      {
        id: "DOC-5-2",
        category: "ID_FRONT",
        title: "CCCD người đại diện (Mặt trước)",
        filename: "CCCD_TruongVanPhat_Truoc.jpg",
        size: "1.0 MB",
        fileFormat: "JPG",
        uploadedAt: "2026-10-28 11:05",
        status: "INVALID",
        required: true,
        adminNote: "Họ tên người đại diện không khớp với giấy phép kinh doanh đính kèm.",
        url: "https://images.unsplash.com/photo-1589829545856-d10d557cf95f?w=1000&auto=format&fit=crop&q=80",
      },
    ],
    history: [
      {
        id: "HIST-5-1",
        timestamp: "2026-10-28 11:20",
        actorName: "Trương Văn Phát (Partner)",
        actorRole: "PARTNER",
        action: "Nộp hồ sơ đăng ký đối tác mới",
        newStatus: "PENDING",
      },
      {
        id: "HIST-5-2",
        timestamp: "2026-10-29 16:45",
        actorName: "Vũ Hoàng Nam (Super Admin)",
        actorRole: "ADMIN",
        action: "Từ chối hồ sơ đối tác (REJECTED)",
        previousStatus: "PENDING",
        newStatus: "REJECTED",
        reason: "Mã số thuế không tồn tại trên cổng thông tin quốc gia và ảnh chụp giấy phép kinh doanh bị mờ.",
      },
    ],
  },
];

// ── Helpers ──────────────────────────────────────────────────────────────────

function normalizePartnerStatus(raw?: string): PartnerOnboardingStatus {
  if (!raw) return "PENDING";
  const u = raw.toUpperCase();
  if (u === "APPROVED") return "APPROVED";
  if (u === "REJECTED") return "REJECTED";
  if (u === "NEEDS_REVISION" || u === "NEED_DOCS" || u === "SUSPENDED") return "NEEDS_REVISION";
  if (u === "VERIFYING") return "VERIFYING";
  return "PENDING";
}

function getPartnerStatusBadge(status: PartnerOnboardingStatus) {
  switch (status) {
    case "PENDING":
      return {
        label: "Chờ thẩm định",
        code: "PENDING",
        bg: "bg-blue-50 text-blue-700 border-blue-200",
        dot: "bg-blue-500",
      };
    case "VERIFYING":
      return {
        label: "Đang thẩm định",
        code: "VERIFYING",
        bg: "bg-purple-50 text-purple-700 border-purple-200",
        dot: "bg-purple-500",
      };
    case "APPROVED":
      return {
        label: "Đã phê duyệt",
        code: "APPROVED",
        bg: "bg-emerald-50 text-emerald-700 border-emerald-200",
        dot: "bg-emerald-500",
      };
    case "NEEDS_REVISION":
      return {
        label: "Yêu cầu bổ sung",
        code: "NEEDS_REVISION",
        bg: "bg-amber-50 text-amber-700 border-amber-200",
        dot: "bg-amber-500",
      };
    case "REJECTED":
      return {
        label: "Đã từ chối",
        code: "REJECTED",
        bg: "bg-rose-50 text-rose-700 border-rose-200",
        dot: "bg-rose-500",
      };
  }
}

function getDocBadge(status: DocVerifyStatus) {
  switch (status) {
    case "VALID":
      return { label: "Hợp lệ", cls: "bg-emerald-50 text-emerald-700 border-emerald-200" };
    case "INVALID":
      return { label: "Không hợp lệ", cls: "bg-rose-50 text-rose-700 border-rose-200" };
    case "NEEDS_REVISION":
      return { label: "Cần bổ sung", cls: "bg-amber-50 text-amber-700 border-amber-200" };
    default:
      return { label: "Chưa kiểm tra", cls: "bg-slate-100 text-slate-600 border-slate-200" };
  }
}

function maskString(str?: string, visiblePrefix = 4, visibleSuffix = 4) {
  if (!str) return "••••••••";
  if (str.length <= visiblePrefix + visibleSuffix) return str;
  const prefix = str.slice(0, visiblePrefix);
  const suffix = str.slice(-visibleSuffix);
  return `${prefix}${"*".repeat(str.length - visiblePrefix - visibleSuffix)}${suffix}`;
}

// ── Main Page Component ──────────────────────────────────────────────────────

export const AdminPartnersPage: React.FC = () => {
  const [applications, setApplications] = useState<PartnerApplicationRecord[]>(FALLBACK_APPLICATIONS);
  const [loading, setLoading] = useState<boolean>(false);

  // List View State
  const [searchQuery, setSearchQuery] = useState<string>("");
  const [statusFilter, setStatusFilter] = useState<string>("ALL");
  const [businessTypeFilter, setBusinessTypeFilter] = useState<string>("ALL");
  const [regionFilter, setRegionFilter] = useState<string>("ALL");
  const [dateFilter, setDateFilter] = useState<string>("");
  const [docCompletenessFilter, setDocCompletenessFilter] = useState<string>("ALL");
  const [sortBy, setSortBy] = useState<"newest" | "oldest" | "name_asc" | "progress">("newest");
  const [currentPage, setCurrentPage] = useState<number>(1);
  const pageSize = 6;

  // Detail View State (Screen B)
  const [selectedPartnerId, setSelectedPartnerId] = useState<string | null>(null);
  const [activeSection, setActiveSection] = useState<DetailSectionKey>("overview");

  // Document Preview Modal
  const [previewDoc, setPreviewDoc] = useState<DocumentItem | null>(null);

  // Mask toggles for sensitive data
  const [revealIdCard, setRevealIdCard] = useState<boolean>(false);
  const [revealBankAccount, setRevealBankAccount] = useState<boolean>(false);

  // Admin Verification Checklists per Partner
  const [checklistsByPartner, setChecklistsByPartner] = useState<
    Record<string, Record<string, ChecklistStatus>>
  >({});
  const [adminNotesByPartner, setAdminNotesByPartner] = useState<Record<string, string>>({});

  // Decision Modals State
  const [showApproveModal, setShowApproveModal] = useState<boolean>(false);
  const [showRevisionModal, setShowRevisionModal] = useState<boolean>(false);
  const [showRejectModal, setShowRejectModal] = useState<boolean>(false);
  const [submittingDecision, setSubmittingDecision] = useState<boolean>(false);

  // Revision Modal Inputs
  const [selectedRevisionDocs, setSelectedRevisionDocs] = useState<string[]>([]);
  const [revisionNoteInput, setRevisionNoteInput] = useState<string>("");

  // Reject Modal Inputs
  const [rejectPreset, setRejectPreset] = useState<string>("");
  const [rejectCustomReason, setRejectCustomReason] = useState<string>("");

  // Fetch partners from API
  const fetchPartners = async (showToast = false) => {
    setLoading(true);
    try {
      const data = await adminApi.getPartners();
      if (Array.isArray(data) && data.length > 0) {
        const mapped: PartnerApplicationRecord[] = data.map((item: any, idx: number) => {
          const fallback = FALLBACK_APPLICATIONS[idx % FALLBACK_APPLICATIONS.length];
          const st = normalizePartnerStatus(item.status);
          const badge = getPartnerStatusBadge(st);
          const rawDocs = Array.isArray(item.documents) && item.documents.length > 0
            ? item.documents.map((d: any, dIdx: number) => ({
                id: d.id || `DOC-${item.id}-${dIdx + 1}`,
                category: d.category || "BUSINESS_LICENSE",
                title: d.title || d.filename || "Tài liệu đối tác",
                filename: d.filename || "TaiLieu.pdf",
                size: d.size || "1.5 MB",
                fileFormat: d.fileFormat || (d.filename?.endsWith(".pdf") ? "PDF" : "JPG"),
                uploadedAt: d.uploadedAt || item.submittedAt || "2026-11-16 09:30",
                status: (d.status as DocVerifyStatus) || (st === "APPROVED" ? "VALID" : st === "REJECTED" ? "INVALID" : "UNCHECKED"),
                required: Boolean(d.required ?? true),
                adminNote: d.adminNote || "",
                url: d.url || fallback.documents[0].url,
              }))
            : fallback.documents;

          return {
            id: String(item.id ?? fallback.id),
            code: item.code || fallback.code,
            hotelName: item.hotelName || item.propertyName || fallback.hotelName,
            companyName: item.companyName || item.businessName || fallback.companyName,
            businessType: item.businessType || fallback.businessType,
            category: item.category || fallback.category,
            repName: item.repName || item.representativeName || fallback.repName,
            taxCode: item.taxCode && item.taxCode !== "Chưa cung cấp" ? item.taxCode : fallback.taxCode,
            idCardNumber: item.idCardNumber && !item.idCardNumber.includes("Xem") ? item.idCardNumber : fallback.idCardNumber,
            idCardDate: item.idCardDate || fallback.idCardDate,
            idCardIssuePlace: item.idCardIssuePlace || fallback.idCardIssuePlace,
            phone: item.phone || fallback.phone,
            email: item.email || fallback.email,
            address: item.address || fallback.address,
            province: item.province || fallback.province,
            roomCount: Number(item.roomCount ?? fallback.roomCount),
            website: item.website || fallback.website,
            establishedDate: item.establishedDate || fallback.establishedDate,
            bankAccount: item.bankAccount || fallback.bankAccount,
            bankName: item.bankName || fallback.bankName,
            bankAccountOwner: item.bankAccountOwner || item.repName?.toUpperCase() || fallback.bankAccountOwner,
            bankBranch: item.bankBranch || fallback.bankBranch,
            payoutCycle: item.payoutCycle === "WEEKLY" ? "Hàng tuần (Thứ 2)" : "Hàng tháng (Ngày 05)",
            commissionRate: Number(item.commissionRate ?? fallback.commissionRate),
            assignedAdmin: item.assignedAdmin || "Vũ Hoàng Nam (Super Admin)",
            legalScore: Number(item.legalScore ?? 100),
            legalCount: item.legalCount || `${rawDocs.length}/4 tài liệu`,
            submittedAt: item.submittedAt || fallback.submittedAt,
            slaDueAt: item.slaDueAt || fallback.slaDueAt,
            slaHoursLeft: Number(item.slaHoursLeft ?? fallback.slaHoursLeft),
            isOverdue: Boolean(item.isOverdue ?? fallback.isOverdue),
            status: st,
            statusLabel: badge.label,
            statusBadgeColor: badge.bg,
            warningText: item.warningText || item.rejectReason || fallback.warningText,
            rejectReason: item.rejectReason || fallback.rejectReason,
            documents: rawDocs,
            history: Array.isArray(item.history) && item.history.length > 0 ? item.history : fallback.history,
          };
        });
        setApplications(mapped);
      }
      if (showToast) {
        toast.success("Đã làm mới danh sách hồ sơ đối tác!");
      }
    } catch (err) {
      console.warn("[AdminPartnersPage] Using fallback data:", err);
      if (showToast) {
        toast.info("Đang hiển thị dữ liệu hồ sơ đối tác hiện tại.");
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchPartners(false);
  }, []);

  // Selected Application
  const selectedPartner = useMemo(
    () => applications.find((a) => String(a.id) === String(selectedPartnerId)) || null,
    [applications, selectedPartnerId]
  );

  // Checklist for currently selected partner
  const currentChecklist = useMemo(() => {
    if (!selectedPartner) return {};
    const key = selectedPartner.id;
    if (checklistsByPartner[key]) return checklistsByPartner[key];
    const defaultStatus: ChecklistStatus =
      selectedPartner.status === "APPROVED"
        ? "VALID"
        : selectedPartner.status === "REJECTED"
        ? "INVALID"
        : "UNCHECKED";
    const initial: Record<string, ChecklistStatus> = {};
    CHECKLIST_CRITERIA.forEach((c) => {
      initial[c.key] = defaultStatus;
    });
    return initial;
  }, [selectedPartner, checklistsByPartner]);

  const updateChecklistCriterion = (key: string, status: ChecklistStatus) => {
    if (!selectedPartner) return;
    const partnerKey = selectedPartner.id;
    setChecklistsByPartner((prev) => ({
      ...prev,
      [partnerKey]: {
        ...(prev[partnerKey] || currentChecklist),
        [key]: status,
      },
    }));
  };

  const markAllChecklistValid = () => {
    if (!selectedPartner) return;
    const partnerKey = selectedPartner.id;
    const allValid: Record<string, ChecklistStatus> = {};
    CHECKLIST_CRITERIA.forEach((c) => {
      allValid[c.key] = "VALID";
    });
    setChecklistsByPartner((prev) => ({
      ...prev,
      [partnerKey]: allValid,
    }));
    toast.success("Đã xác minh toàn bộ 4 tiêu chí bắt buộc là HỢP LỆ!");
  };

  // Checklist stats calculation
  const checklistStats = useMemo(() => {
    const total = CHECKLIST_CRITERIA.length;
    let validCount = 0;
    let invalidCount = 0;
    let uncheckedCount = 0;
    CHECKLIST_CRITERIA.forEach((c) => {
      const st = currentChecklist[c.key] || "UNCHECKED";
      if (st === "VALID") validCount++;
      else if (st === "INVALID") invalidCount++;
      else uncheckedCount++;
    });
    const percent = Math.round((validCount / total) * 100);
    return { total, validCount, invalidCount, uncheckedCount, percent };
  }, [currentChecklist]);

  // 3-Stage Progress Bar state
  const stageStatus = useMemo(() => {
    if (!selectedPartner) {
      return { stage1: "pending", stage2: "pending", stage3: "pending" };
    }
    const isApproved = selectedPartner.status === "APPROVED";
    const isRejected = selectedPartner.status === "REJECTED";
    const isRevision = selectedPartner.status === "NEEDS_REVISION";

    const bizValid = currentChecklist["business_info"] === "VALID";
    const repValid = currentChecklist["representative_id"] === "VALID";
    const bankValid = currentChecklist["bank_account"] === "VALID";
    const legalValid = currentChecklist["legal_docs"] === "VALID";

    const stage1 = bizValid && repValid ? "done" : bizValid || repValid ? "in_progress" : "pending";
    const stage2 = bankValid && legalValid ? "done" : bankValid || legalValid ? "in_progress" : "pending";
    const stage3 = isApproved ? "approved" : isRejected ? "rejected" : isRevision ? "revision" : "pending";

    return { stage1, stage2, stage3 };
  }, [selectedPartner, currentChecklist]);

  // Section Navigation status indicators
  const getNavStatus = (sectionKey: DetailSectionKey): NavItemStatus => {
    if (!selectedPartner) return "UNCHECKED";
    if (sectionKey === "overview") {
      return checklistStats.percent === 100
        ? "COMPLETED"
        : checklistStats.invalidCount > 0
        ? "HAS_ISSUES"
        : "IN_PROGRESS";
    }
    if (sectionKey === "business") {
      const st = currentChecklist["business_info"];
      return st === "VALID" ? "COMPLETED" : st === "INVALID" ? "HAS_ISSUES" : "UNCHECKED";
    }
    if (sectionKey === "representative") {
      const st = currentChecklist["representative_id"];
      return st === "VALID" ? "COMPLETED" : st === "INVALID" ? "HAS_ISSUES" : "UNCHECKED";
    }
    if (sectionKey === "bank") {
      const st = currentChecklist["bank_account"];
      return st === "VALID" ? "COMPLETED" : st === "INVALID" ? "HAS_ISSUES" : "UNCHECKED";
    }
    if (sectionKey === "legal") {
      const st = currentChecklist["legal_docs"];
      return st === "VALID" ? "COMPLETED" : st === "INVALID" ? "HAS_ISSUES" : "UNCHECKED";
    }
    return "COMPLETED";
  };

  // KPI Statistics Counts
  const stats = useMemo(() => {
    const total = applications.length;
    const pending = applications.filter((a) => a.status === "PENDING" || a.status === "VERIFYING").length;
    const approved = applications.filter((a) => a.status === "APPROVED").length;
    const needsRevision = applications.filter((a) => a.status === "NEEDS_REVISION").length;
    const rejected = applications.filter((a) => a.status === "REJECTED").length;
    return { total, pending, approved, needsRevision, rejected };
  }, [applications]);

  // Available regions for filter
  const availableRegions = useMemo(() => {
    const s = new Set<string>();
    applications.forEach((a) => {
      if (a.province) s.add(a.province);
    });
    return Array.from(s);
  }, [applications]);

  // Filtered Applications for Table
  const filteredApplications = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    const list = applications.filter((app) => {
      const matchSearch =
        !q ||
        app.hotelName.toLowerCase().includes(q) ||
        app.companyName.toLowerCase().includes(q) ||
        app.code.toLowerCase().includes(q) ||
        app.taxCode.includes(q) ||
        app.repName.toLowerCase().includes(q) ||
        app.email.toLowerCase().includes(q);

      const matchStatus =
        statusFilter === "ALL" ||
        (statusFilter === "PENDING" && (app.status === "PENDING" || app.status === "VERIFYING")) ||
        app.status === statusFilter;

      const matchBusinessType =
        businessTypeFilter === "ALL" || app.businessType === businessTypeFilter;

      const matchRegion =
        regionFilter === "ALL" ||
        app.province.toLowerCase().includes(regionFilter.toLowerCase()) ||
        app.address.toLowerCase().includes(regionFilter.toLowerCase());

      const matchDate = !dateFilter || app.submittedAt.startsWith(dateFilter);

      const matchCompleteness =
        docCompletenessFilter === "ALL" ||
        (docCompletenessFilter === "FULL" && app.documents.length >= 4) ||
        (docCompletenessFilter === "INCOMPLETE" && app.documents.length < 4);

      return (
        matchSearch &&
        matchStatus &&
        matchBusinessType &&
        matchRegion &&
        matchDate &&
        matchCompleteness
      );
    });

    return [...list].sort((a, b) => {
      if (sortBy === "newest") return b.submittedAt.localeCompare(a.submittedAt);
      if (sortBy === "oldest") return a.submittedAt.localeCompare(b.submittedAt);
      if (sortBy === "name_asc") return a.companyName.localeCompare(b.companyName, "vi");
      if (sortBy === "progress") return b.documents.length - a.documents.length;
      return 0;
    });
  }, [
    applications,
    searchQuery,
    statusFilter,
    businessTypeFilter,
    regionFilter,
    dateFilter,
    docCompletenessFilter,
    sortBy,
  ]);

  // Pagination
  const totalPages = Math.max(1, Math.ceil(filteredApplications.length / pageSize));
  const paginatedApplications = useMemo(() => {
    const start = (currentPage - 1) * pageSize;
    return filteredApplications.slice(start, start + pageSize);
  }, [filteredApplications, currentPage, pageSize]);

  const handleClearFilters = () => {
    setSearchQuery("");
    setStatusFilter("ALL");
    setBusinessTypeFilter("ALL");
    setRegionFilter("ALL");
    setDateFilter("");
    setDocCompletenessFilter("ALL");
    setSortBy("newest");
    setCurrentPage(1);
  };

  const handleOpenDetail = (partner: PartnerApplicationRecord) => {
    setSelectedPartnerId(partner.id);
    setActiveSection("overview");
    setRevealIdCard(false);
    setRevealBankAccount(false);
    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  // Export CSV Report
  const handleExportReport = () => {
    try {
      const headers = [
        "Mã hồ sơ",
        "Tên đối tác",
        "Người đại diện",
        "Mã số thuế",
        "Số điện thoại",
        "Email",
        "Khu vực",
        "Loại hình",
        "Ngày đăng ký",
        "Trạng thái",
      ];
      const rows = applications.map((a) => [
        a.code,
        `"${a.companyName.replace(/"/g, '""')}"`,
        `"${a.repName}"`,
        `'${a.taxCode}`,
        `'${a.phone}`,
        a.email,
        `"${a.province}"`,
        `"${a.businessType}"`,
        a.submittedAt,
        a.statusLabel,
      ]);

      const csvContent =
        "\uFEFF" + [headers.join(","), ...rows.map((e) => e.join(","))].join("\r\n");
      const blob = new Blob([csvContent], { type: "text/csv;charset=utf-8;" });
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = `Bao_Cao_Ho_So_Doi_Tac_MeGo_${new Date().toISOString().slice(0, 10)}.csv`;
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
      URL.revokeObjectURL(url);
      toast.success("Đã xuất danh sách hồ sơ đối tác ra file CSV thành công!");
    } catch {
      toast.error("Không thể xuất báo cáo.");
    }
  };

  // Update single legal document status & note
  const handleUpdateDocument = (
    docId: string,
    updates: Partial<Pick<DocumentItem, "status" | "adminNote">>
  ) => {
    if (!selectedPartner) return;
    setApplications((prev) =>
      prev.map((a) => {
        if (a.id !== selectedPartner.id) return a;
        return {
          ...a,
          documents: a.documents.map((d) => (d.id === docId ? { ...d, ...updates } : d)),
        };
      })
    );
  };

  // ── Action Handlers: Approve / Needs Revision / Reject ──────────────────────

  const handleConfirmApprove = async () => {
    if (!selectedPartner) return;
    if (checklistStats.invalidCount > 0) {
      toast.error(
        `Không thể phê duyệt: Có ${checklistStats.invalidCount} tiêu chí đang bị đánh dấu "Không hợp lệ". Vui lòng kiểm tra lại!`
      );
      return;
    }

    setSubmittingDecision(true);
    try {
      const nowStr = new Date().toISOString().slice(0, 16).replace("T", " ");
      await adminApi.verifyPartner(selectedPartner.id, "approve");

      setApplications((prev) =>
        prev.map((a) => {
          if (a.id !== selectedPartner.id) return a;
          const newHistory: HistoryItem = {
            id: `HIST-${Date.now()}`,
            timestamp: nowStr,
            actorName: "Vũ Hoàng Nam (Super Admin)",
            actorRole: "ADMIN",
            action: "Phê duyệt đối tác (APPROVED)",
            previousStatus: a.status,
            newStatus: "APPROVED",
            note: "Xác thực thành công hồ sơ pháp nhân, thông tin người đại diện và giấy phép kinh doanh. Kích hoạt tài khoản đối tác.",
          };
          return {
            ...a,
            status: "APPROVED",
            statusLabel: "Đã phê duyệt",
            statusBadgeColor: "bg-emerald-50 text-emerald-700 border-emerald-200",
            warningText: undefined,
            rejectReason: undefined,
            history: [newHistory, ...a.history],
          };
        })
      );

      markAllChecklistValid();
      setShowApproveModal(false);
      toast.success(`Đã phê duyệt hồ sơ đối tác "${selectedPartner.companyName}" thành công!`);
    } catch {
      toast.error("Có lỗi xảy ra khi phê duyệt hồ sơ đối tác.");
    } finally {
      setSubmittingDecision(false);
    }
  };

  const handleConfirmNeedsRevision = async () => {
    if (!selectedPartner) return;
    if (!revisionNoteInput.trim() && selectedRevisionDocs.length === 0) {
      toast.warning("Vui lòng chọn tài liệu cần bổ sung hoặc nhập nội dung hướng dẫn chi tiết!");
      return;
    }

    setSubmittingDecision(true);
    try {
      const nowStr = new Date().toISOString().slice(0, 16).replace("T", " ");
      const combinedNote = [
        selectedRevisionDocs.length > 0
          ? `Tài liệu cần bổ sung: ${selectedRevisionDocs.join(", ")}.`
          : "",
        revisionNoteInput.trim(),
      ]
        .filter(Boolean)
        .join(" ");

      await adminApi.verifyPartner(selectedPartner.id, "request_docs", undefined, combinedNote);

      setApplications((prev) =>
        prev.map((a) => {
          if (a.id !== selectedPartner.id) return a;
          const newHistory: HistoryItem = {
            id: `HIST-${Date.now()}`,
            timestamp: nowStr,
            actorName: "Vũ Hoàng Nam (Super Admin)",
            actorRole: "ADMIN",
            action: "Yêu cầu bổ sung hồ sơ (NEEDS_REVISION)",
            previousStatus: a.status,
            newStatus: "NEEDS_REVISION",
            note: combinedNote,
          };
          return {
            ...a,
            status: "NEEDS_REVISION",
            statusLabel: "Yêu cầu bổ sung",
            statusBadgeColor: "bg-amber-50 text-amber-700 border-amber-200",
            warningText: combinedNote,
            rejectReason: combinedNote,
            history: [newHistory, ...a.history],
          };
        })
      );

      setShowRevisionModal(false);
      setSelectedRevisionDocs([]);
      setRevisionNoteInput("");
      toast.info(`Đã gửi yêu cầu bổ sung tới đối tác "${selectedPartner.companyName}".`);
    } catch {
      toast.error("Có lỗi xảy ra khi gửi yêu cầu bổ sung.");
    } finally {
      setSubmittingDecision(false);
    }
  };

  const handleConfirmReject = async () => {
    if (!selectedPartner) return;
    const finalReason = [rejectPreset, rejectCustomReason.trim()].filter(Boolean).join(" — ");
    if (!finalReason) {
      toast.warning("Vui lòng nhập lý do từ chối hồ sơ đối tác bắt buộc!");
      return;
    }

    setSubmittingDecision(true);
    try {
      const nowStr = new Date().toISOString().slice(0, 16).replace("T", " ");
      await adminApi.verifyPartner(selectedPartner.id, "reject", finalReason);

      setApplications((prev) =>
        prev.map((a) => {
          if (a.id !== selectedPartner.id) return a;
          const newHistory: HistoryItem = {
            id: `HIST-${Date.now()}`,
            timestamp: nowStr,
            actorName: "Vũ Hoàng Nam (Super Admin)",
            actorRole: "ADMIN",
            action: "Từ chối hồ sơ đối tác (REJECTED)",
            previousStatus: a.status,
            newStatus: "REJECTED",
            reason: finalReason,
          };
          return {
            ...a,
            status: "REJECTED",
            statusLabel: "Đã từ chối",
            statusBadgeColor: "bg-rose-50 text-rose-700 border-rose-200",
            warningText: finalReason,
            rejectReason: finalReason,
            history: [newHistory, ...a.history],
          };
        })
      );

      setShowRejectModal(false);
      setRejectPreset("");
      setRejectCustomReason("");
      toast.error(`Đã từ chối hồ sơ đối tác "${selectedPartner.companyName}".`);
    } catch {
      toast.error("Có lỗi xảy ra khi từ chối hồ sơ đối tác.");
    } finally {
      setSubmittingDecision(false);
    }
  };

  // ══════════════════════════════════════════════════════════════════════════
  // RENDER 2: SCREEN B — CHI TIẾT THẨM ĐỊNH ĐỐI TÁC (3-COLUMN LAYOUT)
  // ══════════════════════════════════════════════════════════════════════════
  if (selectedPartner) {
    const statusBadge = getPartnerStatusBadge(selectedPartner.status);

    return (
      <div className="space-y-6 pb-24">
        {/* Top Back Navigation */}
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <button
            type="button"
            onClick={() => setSelectedPartnerId(null)}
            className="inline-flex items-center gap-2 text-xs font-bold text-slate-600 hover:text-blue-600 bg-white px-3.5 py-2 rounded-xl border border-slate-200 shadow-2xs transition-colors w-fit"
          >
            <span>←</span>
            <span>Quay lại danh sách đối tác</span>
          </button>

          <div className="text-[11px] font-semibold text-slate-400">
            Duyệt hồ sơ Đối tác &gt; Hồ sơ thẩm định &gt;{" "}
            <span className="text-slate-700 font-bold">{selectedPartner.code}</span>
          </div>
        </div>

        {/* A. Header hồ sơ đối tác */}
        <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5">
          <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-5">
            <div className="flex flex-col sm:flex-row items-start sm:items-center gap-4">
              <div className="w-16 h-16 rounded-2xl bg-blue-50 border border-blue-200 text-blue-600 flex items-center justify-center text-2xl font-black shrink-0">
                {selectedPartner.companyName.charAt(0)}
              </div>

              <div className="space-y-1.5">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="px-2 py-0.5 rounded-md bg-blue-50 text-blue-700 border border-blue-200 font-mono text-[11px] font-bold">
                    {selectedPartner.code}
                  </span>
                  <span className="px-2 py-0.5 rounded-md bg-slate-100 text-slate-700 text-[11px] font-bold">
                    {selectedPartner.businessType}
                  </span>
                  <span
                    className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-bold border ${statusBadge.bg}`}
                  >
                    <span className={`w-1.5 h-1.5 rounded-full ${statusBadge.dot}`} />
                    {statusBadge.label}
                  </span>
                  {selectedPartner.isOverdue && (
                    <span className="px-2 py-0.5 rounded-md bg-rose-50 text-rose-700 border border-rose-200 text-[10px] font-bold animate-pulse">
                      ⚠️ Quá hạn SLA 24h
                    </span>
                  )}
                </div>

                <h1 className="text-lg sm:text-xl font-black text-slate-900 tracking-tight">
                  {selectedPartner.companyName}
                </h1>

                <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-slate-500">
                  <span>
                    👤 Người đại diện: <strong className="text-slate-800">{selectedPartner.repName}</strong>
                  </span>
                  <span>
                    📍 Trụ sở: <strong className="text-slate-800">{selectedPartner.province}</strong>
                  </span>
                  <span>
                    🕒 Ngày nộp: <strong className="text-slate-800">{selectedPartner.submittedAt}</strong>
                  </span>
                  <span>
                    🛡️ Phụ trách: <strong className="text-blue-700">{selectedPartner.assignedAdmin}</strong>
                  </span>
                </div>
              </div>
            </div>

            {/* Quick SLA / Progress Card */}
            <div className="bg-slate-50 border border-slate-200/80 rounded-xl p-3.5 min-w-[240px]">
              <div className="flex items-center justify-between text-xs mb-1.5">
                <span className="font-bold text-slate-700">Tiến độ thẩm định</span>
                <span className="font-black text-blue-600">
                  {checklistStats.validCount}/{checklistStats.total} tiêu chí ({checklistStats.percent}%)
                </span>
              </div>
              <div className="w-full h-2 bg-slate-200 rounded-full overflow-hidden">
                <div
                  className="h-full bg-blue-600 transition-all duration-300"
                  style={{ width: `${checklistStats.percent}%` }}
                />
              </div>
              <div className="flex items-center justify-between text-[11px] text-slate-500 mt-2">
                <span>
                  Hạn SLA:{" "}
                  <strong className={selectedPartner.isOverdue ? "text-rose-600 font-bold" : "text-slate-700"}>
                    {selectedPartner.slaHoursLeft > 0 ? `Còn ${selectedPartner.slaHoursLeft}h` : "Quá hạn"}
                  </strong>
                </span>
                <button
                  type="button"
                  onClick={markAllChecklistValid}
                  className="text-blue-600 hover:underline font-bold"
                >
                  ✓ Xác minh tất cả
                </button>
              </div>
            </div>
          </div>

          {/* Warning Banner if Needs Revision or Rejected */}
          {selectedPartner.status === "NEEDS_REVISION" && selectedPartner.warningText && (
            <div className="mt-4 p-3.5 rounded-xl bg-amber-50/90 border border-amber-200 text-xs text-amber-900 flex items-start gap-2.5">
              <span className="text-base leading-none">⚠️</span>
              <div>
                <div className="font-bold">Yêu cầu bổ sung hồ sơ đã gửi cho đối tác:</div>
                <p className="mt-0.5 text-amber-800">{selectedPartner.warningText}</p>
              </div>
            </div>
          )}

          {selectedPartner.status === "REJECTED" && selectedPartner.rejectReason && (
            <div className="mt-4 p-3.5 rounded-xl bg-rose-50/90 border border-rose-200 text-xs text-rose-900 flex items-start gap-2.5">
              <span className="text-base leading-none">🚫</span>
              <div>
                <div className="font-bold">Hồ sơ đối tác đã bị từ chối:</div>
                <p className="mt-0.5 text-rose-800">{selectedPartner.rejectReason}</p>
              </div>
            </div>
          )}
        </div>

        {/* B. Thanh tiến độ thẩm định (3 giai đoạn) */}
        <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-4">
          <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
            {/* Stage 1 */}
            <div
              className={`p-3 rounded-xl border flex items-center gap-3 ${
                stageStatus.stage1 === "done"
                  ? "bg-emerald-50/50 border-emerald-200 text-emerald-800"
                  : stageStatus.stage1 === "in_progress"
                  ? "bg-blue-50/50 border-blue-200 text-blue-800"
                  : "bg-slate-50 border-slate-200 text-slate-500"
              }`}
            >
              <div
                className={`w-7 h-7 rounded-full flex items-center justify-center text-xs font-black shrink-0 ${
                  stageStatus.stage1 === "done"
                    ? "bg-emerald-600 text-white"
                    : stageStatus.stage1 === "in_progress"
                    ? "bg-blue-600 text-white"
                    : "bg-slate-200 text-slate-600"
                }`}
              >
                {stageStatus.stage1 === "done" ? "✓" : "1"}
              </div>
              <div className="min-w-0">
                <div className="text-xs font-bold leading-tight">1. Xác minh doanh nghiệp</div>
                <div className="text-[11px] opacity-80 mt-0.5">Pháp nhân, MST &amp; Trụ sở</div>
              </div>
            </div>

            {/* Stage 2 */}
            <div
              className={`p-3 rounded-xl border flex items-center gap-3 ${
                stageStatus.stage2 === "done"
                  ? "bg-emerald-50/50 border-emerald-200 text-emerald-800"
                  : stageStatus.stage2 === "in_progress"
                  ? "bg-blue-50/50 border-blue-200 text-blue-800"
                  : "bg-slate-50 border-slate-200 text-slate-500"
              }`}
            >
              <div
                className={`w-7 h-7 rounded-full flex items-center justify-center text-xs font-black shrink-0 ${
                  stageStatus.stage2 === "done"
                    ? "bg-emerald-600 text-white"
                    : stageStatus.stage2 === "in_progress"
                    ? "bg-blue-600 text-white"
                    : "bg-slate-200 text-slate-600"
                }`}
              >
                {stageStatus.stage2 === "done" ? "✓" : "2"}
              </div>
              <div className="min-w-0">
                <div className="text-xs font-bold leading-tight">2. Xác minh tài chính &amp; giấy tờ</div>
                <div className="text-[11px] opacity-80 mt-0.5">Tài khoản ngân hàng &amp; PCCC</div>
              </div>
            </div>

            {/* Stage 3 */}
            <div
              className={`p-3 rounded-xl border flex items-center gap-3 ${
                stageStatus.stage3 === "approved"
                  ? "bg-emerald-50/50 border-emerald-200 text-emerald-800"
                  : stageStatus.stage3 === "rejected"
                  ? "bg-rose-50/50 border-rose-200 text-rose-800"
                  : stageStatus.stage3 === "revision"
                  ? "bg-amber-50/50 border-amber-200 text-amber-800"
                  : "bg-slate-50 border-slate-200 text-slate-500"
              }`}
            >
              <div
                className={`w-7 h-7 rounded-full flex items-center justify-center text-xs font-black shrink-0 ${
                  stageStatus.stage3 === "approved"
                    ? "bg-emerald-600 text-white"
                    : stageStatus.stage3 === "rejected"
                    ? "bg-rose-600 text-white"
                    : stageStatus.stage3 === "revision"
                    ? "bg-amber-500 text-white"
                    : "bg-slate-200 text-slate-600"
                }`}
              >
                {stageStatus.stage3 === "approved"
                  ? "✓"
                  : stageStatus.stage3 === "rejected"
                  ? "✕"
                  : stageStatus.stage3 === "revision"
                  ? "!"
                  : "3"}
              </div>
              <div className="min-w-0">
                <div className="text-xs font-bold leading-tight">3. Kết quả thẩm định</div>
                <div className="text-[11px] opacity-80 mt-0.5">
                  {stageStatus.stage3 === "approved"
                    ? "Đã phê duyệt mở bán"
                    : stageStatus.stage3 === "rejected"
                    ? "Đã từ chối hồ sơ"
                    : stageStatus.stage3 === "revision"
                    ? "Đang chờ đối tác bổ sung"
                    : "Chờ quyết định của Admin"}
                </div>
              </div>
            </div>
          </div>
        </div>

        {/* C. Bố cục 3 Cột: Navigation (Trái) | Nội dung (Giữa) | Thẩm định (Phải) */}
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
          {/* CỘT TRÁI (3 cols) – Navigation 6 mục */}
          <div className="lg:col-span-3 bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-3 space-y-1.5">
            <div className="text-[11px] font-bold text-slate-400 uppercase tracking-wider px-3 py-2">
              Danh mục thẩm định
            </div>

            {[
              { key: "overview", label: "1. Tổng quan hồ sơ", icon: "📊" },
              { key: "business", label: "2. Thông tin doanh nghiệp", icon: "🏢" },
              { key: "representative", label: "3. Người đại diện pháp luật", icon: "👤" },
              { key: "bank", label: "4. Tài khoản ngân hàng", icon: "💳" },
              { key: "legal", label: "5. Hồ sơ pháp lý & PCCC", icon: "📄" },
              { key: "history", label: "6. Lịch sử xét duyệt", icon: "🕒" },
            ].map((nav) => {
              const active = activeSection === nav.key;
              const navSt = getNavStatus(nav.key as DetailSectionKey);

              return (
                <button
                  key={nav.key}
                  type="button"
                  onClick={() => setActiveSection(nav.key as DetailSectionKey)}
                  className={`w-full text-left p-3 rounded-xl text-xs font-bold transition-all flex items-center justify-between gap-2 ${
                    active
                      ? "bg-blue-600 text-white shadow-xs"
                      : "text-slate-700 hover:bg-slate-100"
                  }`}
                >
                  <div className="flex items-center gap-2.5 truncate">
                    <span>{nav.icon}</span>
                    <span className="truncate">{nav.label}</span>
                  </div>

                  {navSt === "COMPLETED" && (
                    <span
                      className={`w-4 h-4 rounded-full text-[10px] flex items-center justify-center font-black ${
                        active ? "bg-white text-emerald-600" : "bg-emerald-100 text-emerald-700"
                      }`}
                      title="Đã hoàn thành kiểm tra"
                    >
                      ✓
                    </span>
                  )}
                  {navSt === "HAS_ISSUES" && (
                    <span
                      className={`w-4 h-4 rounded-full text-[10px] flex items-center justify-center font-black ${
                        active ? "bg-white text-rose-600" : "bg-rose-100 text-rose-700"
                      }`}
                      title="Có vấn đề cần xử lý"
                    >
                      !
                    </span>
                  )}
                </button>
              );
            })}
          </div>

          {/* CỘT GIỮA (6 cols) – Nội dung chi tiết theo mục đang chọn */}
          <div className="lg:col-span-6 space-y-6">
            {/* ── TAB 1: TỔNG QUAN HỒ SƠ ───────────────────────────────────── */}
            {activeSection === "overview" && (
              <div className="space-y-6">
                <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-4">
                  <div className="flex items-center justify-between border-b border-slate-100 pb-3">
                    <h2 className="text-sm font-black text-slate-900">
                      Tóm tắt hồ sơ đối tác kinh doanh
                    </h2>
                    <span className="text-[11px] font-bold text-blue-600 bg-blue-50 px-2.5 py-0.5 rounded-md">
                      Partner Onboarding
                    </span>
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
                    <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold mb-1">Tên đơn vị kinh doanh</div>
                      <div className="font-bold text-slate-900 text-sm">{selectedPartner.companyName}</div>
                    </div>
                    <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold mb-1">Cơ sở lưu trú khởi tạo</div>
                      <div className="font-bold text-slate-900 text-sm">{selectedPartner.hotelName}</div>
                    </div>
                    <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold mb-1">Người đại diện pháp luật</div>
                      <div className="font-bold text-slate-900">{selectedPartner.repName}</div>
                    </div>
                    <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold mb-1">Mã số thuế doanh nghiệp</div>
                      <div className="font-mono font-bold text-blue-700">{selectedPartner.taxCode}</div>
                    </div>
                    <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold mb-1">Số điện thoại liên hệ</div>
                      <div className="font-mono font-bold text-slate-900">{selectedPartner.phone}</div>
                    </div>
                    <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold mb-1">Email đăng ký tài khoản</div>
                      <div className="font-bold text-slate-900">{selectedPartner.email}</div>
                    </div>
                    <div className="sm:col-span-2 p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold mb-1">Địa chỉ trụ sở chính</div>
                      <div className="font-bold text-slate-900">
                        {selectedPartner.address} ({selectedPartner.province})
                      </div>
                    </div>
                  </div>
                </div>

                {/* Hạng mục cần lưu ý hoặc bổ sung */}
                {selectedPartner.warningText && (
                  <div className="bg-amber-50/70 border border-amber-200 rounded-2xl p-5 space-y-2 text-xs">
                    <div className="font-black text-amber-900 flex items-center gap-2 text-sm">
                      <span>⚠️</span>
                      <span>Hạng mục cần xử lý / Yêu cầu đối tác bổ sung:</span>
                    </div>
                    <p className="text-amber-800 leading-relaxed pl-6">
                      {selectedPartner.warningText}
                    </p>
                  </div>
                )}
              </div>
            )}

            {/* ── TAB 2: THÔNG TIN DOANH NGHIỆP ────────────────────────────── */}
            {activeSection === "business" && (
              <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-5">
                <div className="border-b border-slate-100 pb-3 flex items-center justify-between">
                  <h2 className="text-sm font-black text-slate-900">
                    Thông tin Pháp nhân &amp; Doanh nghiệp
                  </h2>
                  <span className="text-[11px] font-bold text-blue-600 bg-blue-50 px-2.5 py-0.5 rounded-md">
                    Mã số thuế: {selectedPartner.taxCode}
                  </span>
                </div>

                <div className="space-y-4">
                  <div className="text-xs font-bold text-slate-800 uppercase tracking-wider">
                    1. Thông tin đăng ký pháp lý
                  </div>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
                    <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold">Tên pháp nhân đầy đủ</div>
                      <div className="font-bold text-slate-900 mt-0.5">{selectedPartner.companyName}</div>
                    </div>
                    <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold">Tên thương mại / Cơ sở</div>
                      <div className="font-bold text-slate-900 mt-0.5">{selectedPartner.hotelName}</div>
                    </div>
                    <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold">Loại hình kinh doanh</div>
                      <div className="font-bold text-slate-900 mt-0.5">{selectedPartner.businessType}</div>
                    </div>
                    <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold">Mã số thuế doanh nghiệp</div>
                      <div className="font-mono font-bold text-blue-700 mt-0.5">{selectedPartner.taxCode}</div>
                    </div>
                    <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold">Ngày thành lập</div>
                      <div className="font-bold text-slate-900 mt-0.5">{selectedPartner.establishedDate}</div>
                    </div>
                    <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold">Ngành nghề kinh doanh chính</div>
                      <div className="font-bold text-slate-900 mt-0.5">Dịch vụ lưu trú &amp; Du lịch nghỉ dưỡng</div>
                    </div>
                    <div className="sm:col-span-2 p-3 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold">Địa chỉ trụ sở chính đăng ký kinh doanh</div>
                      <div className="font-bold text-slate-900 mt-0.5">{selectedPartner.address}</div>
                    </div>
                  </div>

                  <div className="text-xs font-bold text-slate-800 uppercase tracking-wider pt-3">
                    2. Thông tin liên hệ chính thức
                  </div>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
                    <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold">Email chính thức</div>
                      <div className="font-bold text-slate-900 mt-0.5">{selectedPartner.email}</div>
                    </div>
                    <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold">Hotline liên hệ</div>
                      <div className="font-mono font-bold text-slate-900 mt-0.5">{selectedPartner.phone}</div>
                    </div>
                    <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold">Website chính thức</div>
                      <div className="font-bold text-blue-600 mt-0.5">{selectedPartner.website}</div>
                    </div>
                    <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                      <div className="text-slate-400 font-semibold">Khu vực địa phương</div>
                      <div className="font-bold text-slate-900 mt-0.5">{selectedPartner.province}</div>
                    </div>
                  </div>
                </div>
              </div>
            )}

            {/* ── TAB 3: NGƯỜI ĐẠI DIỆN PHÁP LUẬT ──────────────────────────── */}
            {activeSection === "representative" && (
              <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-5">
                <div className="border-b border-slate-100 pb-3 flex items-center justify-between">
                  <h2 className="text-sm font-black text-slate-900">
                    Định danh Người đại diện pháp luật
                  </h2>
                  <button
                    type="button"
                    onClick={() => setRevealIdCard((prev) => !prev)}
                    className="text-xs font-bold text-blue-600 hover:underline"
                  >
                    {revealIdCard ? "Ẩn số CCCD 👁️" : "Xem đầy đủ số CCCD 👁️"}
                  </button>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3.5 text-xs">
                  <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold">Họ và tên người đại diện</div>
                    <div className="font-bold text-slate-900 text-sm mt-0.5">{selectedPartner.repName}</div>
                  </div>
                  <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold">Chức vụ trong doanh nghiệp</div>
                    <div className="font-bold text-slate-900 mt-0.5">Tổng Giám Đốc / Người đại diện pháp luật</div>
                  </div>
                  <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold">Số CCCD / Hộ chiếu</div>
                    <div className="font-mono font-bold text-slate-900 mt-0.5">
                      {revealIdCard ? selectedPartner.idCardNumber : maskString(selectedPartner.idCardNumber, 4, 4)}
                    </div>
                  </div>
                  <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold">Ngày cấp &amp; Nơi cấp</div>
                    <div className="font-bold text-slate-900 mt-0.5">
                      {selectedPartner.idCardDate} • {selectedPartner.idCardIssuePlace}
                    </div>
                  </div>
                  <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold">Số điện thoại cá nhân</div>
                    <div className="font-mono font-bold text-slate-900 mt-0.5">{selectedPartner.phone}</div>
                  </div>
                  <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold">Email người đại diện</div>
                    <div className="font-bold text-slate-900 mt-0.5">{selectedPartner.email}</div>
                  </div>
                </div>

                <div className="space-y-3 pt-2">
                  <div className="text-xs font-bold text-slate-800 uppercase tracking-wider">
                    Hình ảnh giấy tờ định danh (CCCD / Hộ chiếu)
                  </div>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                    {selectedPartner.documents
                      .filter((d) => d.category === "ID_FRONT" || d.category === "ID_BACK")
                      .map((doc) => (
                        <div
                          key={doc.id}
                          onClick={() => setPreviewDoc(doc)}
                          className="cursor-pointer group rounded-xl border border-slate-200 overflow-hidden bg-slate-50 hover:shadow-md transition-all"
                        >
                          <div className="h-44 overflow-hidden bg-slate-100 relative">
                            <img
                              src={doc.url}
                              alt={doc.title}
                              className="w-full h-full object-cover group-hover:scale-105 transition-transform"
                            />
                            <span className="absolute top-2 left-2 px-2 py-0.5 rounded bg-slate-900/75 text-white text-[10px] font-bold">
                              {doc.title.includes("trước") ? "Mặt trước" : "Mặt sau"}
                            </span>
                          </div>
                          <div className="p-2.5 flex items-center justify-between text-xs font-bold text-slate-700">
                            <span className="line-clamp-1">{doc.title}</span>
                            <span className="text-blue-600 shrink-0">Phóng to ⤢</span>
                          </div>
                        </div>
                      ))}
                  </div>
                </div>
              </div>
            )}

            {/* ── TAB 4: TÀI KHOẢN NGÂN HÀNG ───────────────────────────────── */}
            {activeSection === "bank" && (
              <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-5">
                <div className="border-b border-slate-100 pb-3 flex items-center justify-between">
                  <h2 className="text-sm font-black text-slate-900">
                    Tài khoản ngân hàng đối soát &amp; Chi trả doanh thu
                  </h2>
                  <button
                    type="button"
                    onClick={() => setRevealBankAccount((prev) => !prev)}
                    className="text-xs font-bold text-blue-600 hover:underline"
                  >
                    {revealBankAccount ? "Ẩn số tài khoản 👁️" : "Xem đầy đủ số tài khoản 👁️"}
                  </button>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3.5 text-xs">
                  <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold">Ngân hàng thụ hưởng</div>
                    <div className="font-bold text-slate-900 text-sm mt-0.5">{selectedPartner.bankName}</div>
                  </div>
                  <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold">Số tài khoản</div>
                    <div className="font-mono font-black text-blue-700 text-sm mt-0.5">
                      {revealBankAccount
                        ? selectedPartner.bankAccount
                        : maskString(selectedPartner.bankAccount, 4, 3)}
                    </div>
                  </div>
                  <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold">Tên chủ tài khoản thụ hưởng</div>
                    <div className="font-bold text-slate-900 mt-0.5">{selectedPartner.bankAccountOwner}</div>
                  </div>
                  <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold">Chi nhánh mở tài khoản</div>
                    <div className="font-bold text-slate-900 mt-0.5">{selectedPartner.bankBranch}</div>
                  </div>
                  <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold">Chu kỳ chi trả doanh thu Payout</div>
                    <div className="font-bold text-slate-900 mt-0.5">{selectedPartner.payoutCycle}</div>
                  </div>
                  <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold">Tỷ lệ hoa hồng thỏa thuận sàn</div>
                    <div className="font-black text-emerald-700 mt-0.5">{selectedPartner.commissionRate}% GMV</div>
                  </div>
                </div>

                {/* Bank Match Verification Banner */}
                <div className="p-4 rounded-xl bg-emerald-50/70 border border-emerald-200 text-xs text-emerald-900 space-y-1">
                  <div className="font-black flex items-center gap-1.5 text-emerald-800">
                    <span>✓</span>
                    <span>Kết quả đối chiếu tự động:</span>
                  </div>
                  <p className="text-emerald-800 leading-relaxed">
                    Tên chủ tài khoản thụ hưởng <strong>"{selectedPartner.bankAccountOwner}"</strong> trùng khớp hoàn toàn với pháp nhân kinh doanh đăng ký trên hệ thống MeGo.
                  </p>
                </div>
              </div>
            )}

            {/* ── TAB 5: HỒ SƠ PHÁP LÝ & PCCC (DOCUMENT VERIFICATION) ───────── */}
            {activeSection === "legal" && (
              <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-5">
                <div className="border-b border-slate-100 pb-3 flex items-center justify-between">
                  <div>
                    <h2 className="text-sm font-black text-slate-900">
                      Thẩm định Hồ sơ Pháp lý &amp; Tiêu chuẩn PCCC
                    </h2>
                    <p className="text-xs text-slate-500 mt-0.5">
                      Admin kiểm tra từng tài liệu gốc, đánh dấu trạng thái hợp lệ và nhập lý do yêu cầu bổ sung nếu có.
                    </p>
                  </div>
                </div>

                <div className="space-y-4">
                  {selectedPartner.documents.map((doc) => {
                    const badge = getDocBadge(doc.status);

                    return (
                      <div
                        key={doc.id}
                        className="p-4 rounded-xl border border-slate-200/80 bg-slate-50/50 space-y-3"
                      >
                        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-3">
                          <div className="space-y-1">
                            <div className="flex flex-wrap items-center gap-2">
                              <span className="font-bold text-slate-900 text-sm">{doc.title}</span>
                              {doc.required ? (
                                <span className="px-2 py-0.5 rounded bg-slate-200 text-slate-700 text-[10px] font-bold">
                                  Bắt buộc
                                </span>
                              ) : (
                                <span className="px-2 py-0.5 rounded bg-slate-100 text-slate-500 text-[10px] font-medium">
                                  Tùy chọn
                                </span>
                              )}
                              <span
                                className={`px-2.5 py-0.5 rounded-full text-[11px] font-bold border ${badge.cls}`}
                              >
                                {badge.label}
                              </span>
                            </div>
                            <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-slate-500">
                              <span>
                                📄 File: <strong className="font-mono text-slate-700">{doc.filename}</strong>
                              </span>
                              <span>
                                Định dạng: <strong className="text-blue-600">{doc.fileFormat}</strong> ({doc.size})
                              </span>
                              <span>Ngày nộp: {doc.uploadedAt}</span>
                            </div>
                          </div>

                          <div className="flex flex-wrap items-center gap-2">
                            <button
                              type="button"
                              onClick={() => setPreviewDoc(doc)}
                              className="px-3 py-1.5 rounded-lg bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold transition-colors"
                            >
                              👁️ Xem tài liệu
                            </button>
                            <a
                              href={doc.url}
                              download={doc.filename}
                              target="_blank"
                              rel="noreferrer"
                              className="px-3 py-1.5 rounded-lg bg-white hover:bg-slate-100 text-slate-700 border border-slate-200 text-xs font-bold transition-colors"
                            >
                              ⬇ Tải về
                            </a>

                            <select
                              value={doc.status}
                              onChange={(e) =>
                                handleUpdateDocument(doc.id, {
                                  status: e.target.value as DocVerifyStatus,
                                })
                              }
                              aria-label={`Trạng thái kiểm tra ${doc.title}`}
                              className="px-2.5 py-1.5 rounded-lg bg-white border border-slate-200 text-xs font-bold text-slate-800"
                            >
                              <option value="UNCHECKED">Chưa kiểm tra</option>
                              <option value="VALID">✓ Hợp lệ</option>
                              <option value="NEEDS_REVISION">⚠ Cần bổ sung</option>
                              <option value="INVALID">✕ Không hợp lệ</option>
                            </select>
                          </div>
                        </div>

                        {/* Note per document */}
                        <div className="flex flex-col sm:flex-row items-start sm:items-center gap-2 pt-2 border-t border-slate-200/60 text-xs">
                          <span className="font-bold text-slate-600 shrink-0">Ghi chú của Admin:</span>
                          <input
                            type="text"
                            value={doc.adminNote}
                            onChange={(e) =>
                              handleUpdateDocument(doc.id, { adminNote: e.target.value })
                            }
                            placeholder="Nhập nhận xét hoặc hướng dẫn bổ sung cho tài liệu này..."
                            className="w-full px-3 py-1.5 rounded-lg bg-white border border-slate-200 text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
                          />
                        </div>
                      </div>
                    );
                  })}
                </div>
              </div>
            )}

            {/* ── TAB 6: LỊCH SỬ XÉT DUYỆT (TIMELINE) ──────────────────────── */}
            {activeSection === "history" && (
              <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-5">
                <div className="border-b border-slate-100 pb-3">
                  <h2 className="text-sm font-black text-slate-900">
                    Lịch sử Thẩm định &amp; Quyết định Hồ sơ
                  </h2>
                  <p className="text-xs text-slate-500 mt-0.5">
                    Ghi nhận đầy đủ thời gian gửi hồ sơ, người thực hiện và kết quả thẩm định.
                  </p>
                </div>

                <div className="relative pl-6 border-l-2 border-slate-200 space-y-6 my-2">
                  {selectedPartner.history.map((h) => {
                    const isApprove = h.newStatus === "APPROVED";
                    const isReject = h.newStatus === "REJECTED";
                    const isRevision = h.newStatus === "NEEDS_REVISION";

                    return (
                      <div key={h.id} className="relative">
                        <span
                          className={`absolute -left-[31px] top-1 w-4 h-4 rounded-full border-2 border-white shadow-xs ${
                            isApprove
                              ? "bg-emerald-500"
                              : isReject
                              ? "bg-rose-500"
                              : isRevision
                              ? "bg-amber-500"
                              : "bg-blue-600"
                          }`}
                        />
                        <div className="p-4 rounded-xl bg-slate-50 border border-slate-200/80 space-y-1.5 text-xs">
                          <div className="flex flex-wrap items-center justify-between gap-2">
                            <div className="font-black text-slate-900 text-sm">{h.action}</div>
                            <span className="font-mono text-slate-500 font-semibold">
                              🕒 {h.timestamp}
                            </span>
                          </div>

                          <div className="text-slate-600">
                            Thực hiện bởi: <strong className="text-slate-900">{h.actorName}</strong>
                          </div>

                          {(h.note || h.reason) && (
                            <div className="mt-2 p-2.5 rounded-lg bg-white border border-slate-200/70 text-slate-700">
                              {h.reason && (
                                <div>
                                  <strong>Lý do từ chối:</strong> {h.reason}
                                </div>
                              )}
                              {h.note && (
                                <div>
                                  <strong>Ghi chú:</strong> {h.note}
                                </div>
                              )}
                            </div>
                          )}
                        </div>
                      </div>
                    );
                  })}
                </div>
              </div>
            )}
          </div>

          {/* CỘT PHẢI (3 cols) – Khu vực kiểm tra của Admin (Sticky Sidebar) */}
          <div className="lg:col-span-3 bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-4 lg:sticky lg:top-4">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <div>
                <h3 className="text-sm font-black text-slate-900">Checklist Thẩm định</h3>
                <p className="text-[11px] text-slate-500 mt-0.5">Xác minh 4 tiêu chí bắt buộc</p>
              </div>
              <span className="px-2.5 py-1 rounded-full bg-blue-50 text-blue-700 font-black text-xs">
                {checklistStats.percent}%
              </span>
            </div>

            <div className="space-y-3">
              {CHECKLIST_CRITERIA.map((criterion) => {
                const st = currentChecklist[criterion.key] || "UNCHECKED";

                return (
                  <div
                    key={criterion.key}
                    className={`p-3 rounded-xl border transition-colors ${
                      st === "VALID"
                        ? "bg-emerald-50/40 border-emerald-200"
                        : st === "INVALID"
                        ? "bg-rose-50/40 border-rose-200"
                        : "bg-slate-50/70 border-slate-200/80"
                    }`}
                  >
                    <div className="flex items-start justify-between gap-1.5">
                      <div>
                        <div className="text-xs font-bold text-slate-900">
                          {criterion.label} <span className="text-rose-500">*</span>
                        </div>
                        <p className="text-[11px] text-slate-500 mt-0.5">
                          {criterion.description}
                        </p>
                      </div>
                      <button
                        type="button"
                        onClick={() => setActiveSection(criterion.sectionTarget)}
                        className="text-[10px] font-bold text-blue-600 hover:underline shrink-0"
                      >
                        Xem →
                      </button>
                    </div>

                    <div className="flex items-center gap-1.5 mt-2.5 pt-2 border-t border-slate-200/50">
                      <button
                        type="button"
                        onClick={() => updateChecklistCriterion(criterion.key, "VALID")}
                        className={`flex-1 py-1 rounded-lg text-[10px] font-bold transition-colors ${
                          st === "VALID"
                            ? "bg-emerald-600 text-white"
                            : "bg-white text-emerald-700 border border-emerald-200 hover:bg-emerald-50"
                        }`}
                      >
                        ✓ Hợp lệ
                      </button>
                      <button
                        type="button"
                        onClick={() => updateChecklistCriterion(criterion.key, "INVALID")}
                        className={`flex-1 py-1 rounded-lg text-[10px] font-bold transition-colors ${
                          st === "INVALID"
                            ? "bg-rose-600 text-white"
                            : "bg-white text-rose-700 border border-rose-200 hover:bg-rose-50"
                        }`}
                      >
                        ✕ Không hợp lệ
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>

            {/* Admin Private Note */}
            <div className="space-y-1.5 pt-2 border-t border-slate-100 text-xs">
              <label className="font-bold text-slate-700 block">Ghi chú nội bộ Admin</label>
              <textarea
                rows={3}
                value={adminNotesByPartner[selectedPartner.id] || ""}
                onChange={(e) =>
                  setAdminNotesByPartner((prev) => ({
                    ...prev,
                    [selectedPartner.id]: e.target.value,
                  }))
                }
                placeholder="Nhập ghi chú thẩm định riêng của bạn (chỉ Admin xem được)..."
                className="w-full p-2.5 rounded-xl border border-slate-200 text-xs text-slate-800 bg-slate-50 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
              />
            </div>
          </div>
        </div>

        {/* ── D. STICKY DECISION ACTION BAR (ĐÁY MÀN HÌNH) ──────────────────── */}
        <div className="fixed bottom-0 left-0 right-0 lg:left-64 z-30 bg-white/95 backdrop-blur-md border-t border-slate-200 shadow-lg px-6 py-3.5">
          <div className="max-w-7xl mx-auto flex flex-col sm:flex-row items-center justify-between gap-3">
            <div className="flex items-center gap-3 text-xs">
              <span className="font-bold text-slate-900">{selectedPartner.companyName}</span>
              <span
                className={`px-2.5 py-0.5 rounded-full text-[11px] font-bold border ${statusBadge.bg}`}
              >
                {statusBadge.label}
              </span>
              <span className="hidden md:inline text-slate-500">
                Xác minh: <strong>{checklistStats.validCount}/{checklistStats.total}</strong> tiêu chí
              </span>
            </div>

            <div className="flex flex-wrap items-center gap-2.5">
              <button
                type="button"
                onClick={() => setShowRejectModal(true)}
                className="px-4 py-2 rounded-xl bg-rose-50 hover:bg-rose-100 text-rose-700 border border-rose-200 text-xs font-bold transition-colors"
              >
                ✕ Từ chối hồ sơ
              </button>

              <button
                type="button"
                onClick={() => setShowRevisionModal(true)}
                className="px-4 py-2 rounded-xl bg-amber-50 hover:bg-amber-100 text-amber-800 border border-amber-200 text-xs font-bold transition-colors"
              >
                ⚠ Yêu cầu bổ sung
              </button>

              <button
                type="button"
                onClick={() => setShowApproveModal(true)}
                className="px-5 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-bold shadow-xs transition-colors"
              >
                ✓ Phê duyệt đối tác
              </button>
            </div>
          </div>
        </div>

        {/* ── DOCUMENT PREVIEW MODAL ────────────────────────────────────────── */}
        {previewDoc && (
          <div className="fixed inset-0 z-50 bg-slate-900/70 backdrop-blur-xs flex items-center justify-center p-4">
            <div className="bg-white rounded-2xl max-w-3xl w-full overflow-hidden border border-slate-200 shadow-2xl">
              <div className="flex items-center justify-between px-5 py-3.5 border-b border-slate-200">
                <div>
                  <h3 className="text-sm font-black text-slate-900">{previewDoc.title}</h3>
                  <p className="text-[11px] text-slate-500 font-mono">
                    {previewDoc.filename} • Định dạng {previewDoc.fileFormat} ({previewDoc.size})
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => setPreviewDoc(null)}
                  className="px-3 py-1 rounded-lg bg-slate-100 hover:bg-slate-200 text-xs font-bold text-slate-700"
                >
                  Đóng ✕
                </button>
              </div>

              <div className="p-5 bg-slate-100 max-h-[65vh] overflow-y-auto flex flex-col items-center">
                <img
                  src={previewDoc.url}
                  alt={previewDoc.title}
                  className="max-h-[52vh] object-contain rounded-lg border border-slate-300 shadow-xs bg-white"
                />
                <div className="mt-3 text-xs text-slate-600 text-center">
                  Tài liệu pháp lý gốc do đối tác <strong>{selectedPartner.companyName}</strong> nộp ngày {previewDoc.uploadedAt}.
                </div>
              </div>

              <div className="px-5 py-3.5 bg-white border-t border-slate-200 flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => {
                      handleUpdateDocument(previewDoc.id, { status: "VALID" });
                      setPreviewDoc(null);
                      toast.success(`Đã đánh dấu "${previewDoc.title}" là Hợp lệ!`);
                    }}
                    className="px-3 py-1.5 rounded-lg bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-bold"
                  >
                    ✓ Đánh dấu Hợp lệ
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      handleUpdateDocument(previewDoc.id, { status: "NEEDS_REVISION" });
                      setPreviewDoc(null);
                      toast.info(`Đã đánh dấu "${previewDoc.title}" cần bổ sung.`);
                    }}
                    className="px-3 py-1.5 rounded-lg bg-amber-500 hover:bg-amber-600 text-white text-xs font-bold"
                  >
                    ⚠ Cần bổ sung
                  </button>
                </div>
                <a
                  href={previewDoc.url}
                  download={previewDoc.filename}
                  target="_blank"
                  rel="noreferrer"
                  className="px-3.5 py-1.5 rounded-lg bg-slate-100 hover:bg-slate-200 text-slate-800 text-xs font-bold"
                >
                  ⬇ Tải file gốc
                </a>
              </div>
            </div>
          </div>
        )}

        {/* ── MODAL A: PHÊ DUYỆT ĐỐI TÁC ────────────────────────────────────── */}
        {showApproveModal && (
          <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-xs flex items-center justify-center p-4">
            <div className="bg-white rounded-2xl max-w-md w-full p-6 border border-slate-200 shadow-xl space-y-4">
              <div className="flex items-center justify-between">
                <h3 className="text-base font-black text-slate-900">
                  Xác nhận Phê duyệt Đối tác
                </h3>
                <button
                  type="button"
                  onClick={() => setShowApproveModal(false)}
                  className="text-slate-400 hover:text-slate-600 text-sm font-bold"
                >
                  ✕
                </button>
              </div>

              <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-200/80 space-y-1.5 text-xs">
                <div>
                  <span className="text-slate-500">Đối tác:</span>{" "}
                  <strong className="text-slate-900">{selectedPartner.companyName}</strong> (
                  {selectedPartner.code})
                </div>
                <div>
                  <span className="text-slate-500">Người đại diện:</span>{" "}
                  <strong className="text-slate-900">{selectedPartner.repName}</strong>
                </div>
                <div>
                  <span className="text-slate-500">Mã số thuế:</span>{" "}
                  <strong className="font-mono text-blue-700">{selectedPartner.taxCode}</strong>
                </div>
                <div>
                  <span className="text-slate-500">Tiêu chí thẩm định:</span>{" "}
                  <strong className="text-emerald-700 font-bold">
                    {checklistStats.validCount}/{checklistStats.total} tiêu chí hợp lệ
                  </strong>
                </div>
              </div>

              <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-xs text-emerald-900 leading-relaxed">
                <strong>Quyền hạn sau khi phê duyệt:</strong> Tài khoản Partner sẽ được kích hoạt trạng thái{" "}
                <strong>APPROVED</strong>, cho phép đăng nhập tạo và mở bán khách sạn trên hệ thống MeGo.
              </div>

              <div className="flex items-center justify-end gap-2.5 pt-2">
                <button
                  type="button"
                  onClick={() => setShowApproveModal(false)}
                  className="px-4 py-2 rounded-xl bg-slate-100 hover:bg-slate-200 text-slate-700 text-xs font-bold"
                >
                  Hủy
                </button>
                <button
                  type="button"
                  disabled={submittingDecision}
                  onClick={handleConfirmApprove}
                  className="px-4 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-bold shadow-xs disabled:opacity-50"
                >
                  {submittingDecision ? "Đang xử lý..." : "✓ Xác nhận phê duyệt"}
                </button>
              </div>
            </div>
          </div>
        )}

        {/* ── MODAL B: YÊU CẦU BỔ SUNG HỒ SƠ ────────────────────────────────── */}
        {showRevisionModal && (
          <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-xs flex items-center justify-center p-4">
            <div className="bg-white rounded-2xl max-w-lg w-full p-6 border border-slate-200 shadow-xl space-y-4 max-h-[90vh] overflow-y-auto">
              <div className="flex items-center justify-between">
                <h3 className="text-base font-black text-amber-900">
                  Yêu cầu Đối tác Bổ sung Hồ sơ
                </h3>
                <button
                  type="button"
                  onClick={() => setShowRevisionModal(false)}
                  className="text-slate-400 hover:text-slate-600 text-sm font-bold"
                >
                  ✕
                </button>
              </div>

              <p className="text-xs text-slate-500">
                Chọn các tài liệu còn thiếu/sai sót và nhập hướng dẫn chi tiết để thông báo cho đối tác{" "}
                <strong>{selectedPartner.companyName}</strong>.
              </p>

              <div className="space-y-2">
                <div className="text-xs font-bold text-slate-800">
                  Chọn các tài liệu cần bổ sung:
                </div>
                <div className="grid grid-cols-1 gap-1.5 max-h-44 overflow-y-auto p-2.5 rounded-xl bg-slate-50 border border-slate-200">
                  {REVISION_DOC_OPTIONS.map((item) => {
                    const checked = selectedRevisionDocs.includes(item);
                    return (
                      <label
                        key={item}
                        className="flex items-center gap-2 text-xs text-slate-700 cursor-pointer hover:text-slate-900"
                      >
                        <input
                          type="checkbox"
                          checked={checked}
                          onChange={(e) => {
                            if (e.target.checked) {
                              setSelectedRevisionDocs((prev) => [...prev, item]);
                            } else {
                              setSelectedRevisionDocs((prev) => prev.filter((i) => i !== item));
                            }
                          }}
                          className="rounded border-slate-300 text-blue-600 focus:ring-blue-500"
                        />
                        <span>{item}</span>
                      </label>
                    );
                  })}
                </div>
              </div>

              <div className="space-y-1.5">
                <label className="text-xs font-bold text-slate-800 block">
                  Nội dung yêu cầu chi tiết <span className="text-rose-500">*</span>
                </label>
                <textarea
                  rows={4}
                  value={revisionNoteInput}
                  onChange={(e) => setRevisionNoteInput(e.target.value)}
                  placeholder="Nhập cụ thể các điểm cần đối tác chỉnh sửa, bổ sung hoặc tải lại..."
                  className="w-full p-3 rounded-xl border border-slate-200 text-xs text-slate-800 focus:outline-none focus:ring-2 focus:ring-amber-500/20"
                />
              </div>

              <div className="flex items-center justify-end gap-2.5 pt-2">
                <button
                  type="button"
                  onClick={() => setShowRevisionModal(false)}
                  className="px-4 py-2 rounded-xl bg-slate-100 hover:bg-slate-200 text-slate-700 text-xs font-bold"
                >
                  Hủy
                </button>
                <button
                  type="button"
                  disabled={submittingDecision}
                  onClick={handleConfirmNeedsRevision}
                  className="px-4 py-2 rounded-xl bg-amber-500 hover:bg-amber-600 text-white text-xs font-bold shadow-xs disabled:opacity-50"
                >
                  {submittingDecision ? "Đang gửi..." : "Gửi yêu cầu bổ sung"}
                </button>
              </div>
            </div>
          </div>
        )}

        {/* ── MODAL C: TỪ CHỐI HỒ SƠ ────────────────────────────────────────── */}
        {showRejectModal && (
          <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-xs flex items-center justify-center p-4">
            <div className="bg-white rounded-2xl max-w-lg w-full p-6 border border-slate-200 shadow-xl space-y-4">
              <div className="flex items-center justify-between">
                <h3 className="text-base font-black text-rose-700">
                  Từ chối Hồ sơ Đối tác
                </h3>
                <button
                  type="button"
                  onClick={() => setShowRejectModal(false)}
                  className="text-slate-400 hover:text-slate-600 text-sm font-bold"
                >
                  ✕
                </button>
              </div>

              <p className="text-xs text-slate-500">
                Bạn đang từ chối hồ sơ đối tác <strong>{selectedPartner.companyName}</strong>. Vui lòng chọn hoặc nhập lý do từ chối bắt buộc.
              </p>

              <div className="space-y-1.5">
                <label className="text-xs font-bold text-slate-800 block">
                  Nhóm lý do từ chối phổ biến
                </label>
                <select
                  value={rejectPreset}
                  onChange={(e) => setRejectPreset(e.target.value)}
                  aria-label="Nhóm lý do từ chối đối tác"
                  className="w-full p-2.5 rounded-xl border border-slate-200 text-xs text-slate-800 bg-slate-50"
                >
                  <option value="">-- Chọn lý do từ chối --</option>
                  {REJECTION_PRESET_REASONS.map((r) => (
                    <option key={r} value={r}>
                      {r}
                    </option>
                  ))}
                </select>
              </div>

              <div className="space-y-1.5">
                <label className="text-xs font-bold text-slate-800 block">
                  Chi tiết lý do từ chối <span className="text-rose-500">*</span>
                </label>
                <textarea
                  rows={3}
                  value={rejectCustomReason}
                  onChange={(e) => setRejectCustomReason(e.target.value)}
                  placeholder="Nhập cụ thể lý do từ chối để lưu vào lịch sử thẩm định và thông báo cho đối tác..."
                  className="w-full p-3 rounded-xl border border-slate-200 text-xs text-slate-800 focus:outline-none focus:ring-2 focus:ring-rose-500/20"
                />
              </div>

              <div className="flex items-center justify-end gap-2.5 pt-2">
                <button
                  type="button"
                  onClick={() => setShowRejectModal(false)}
                  className="px-4 py-2 rounded-xl bg-slate-100 hover:bg-slate-200 text-slate-700 text-xs font-bold"
                >
                  Hủy
                </button>
                <button
                  type="button"
                  disabled={submittingDecision}
                  onClick={handleConfirmReject}
                  className="px-4 py-2 rounded-xl bg-rose-600 hover:bg-rose-700 text-white text-xs font-bold shadow-xs disabled:opacity-50"
                >
                  {submittingDecision ? "Đang xử lý..." : "✕ Xác nhận từ chối"}
                </button>
              </div>
            </div>
          </div>
        )}
      </div>
    );
  }

  // ══════════════════════════════════════════════════════════════════════════
  // RENDER 1: SCREEN A — DANH SÁCH HỒ SƠ ĐỐI TÁC
  // ══════════════════════════════════════════════════════════════════════════
  return (
    <div className="space-y-6">
      {/* A. Khu vực tiêu đề */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-2 border-b border-slate-200/60">
        <div>
          <div className="text-[11px] font-semibold text-slate-400 mb-1">
            Điều hành &amp; Đối tác &gt; Duyệt hồ sơ Đối tác
          </div>
          <h1 className="text-xl sm:text-2xl font-black text-slate-900 tracking-tight">
            Duyệt hồ sơ đối tác
          </h1>
          <p className="text-xs text-slate-500 mt-1">
            Kiểm tra và xác minh thông tin doanh nghiệp, người đại diện và hồ sơ pháp lý trước khi kích hoạt quyền kinh doanh trên MeGo.
          </p>
        </div>

        <div className="flex items-center gap-2.5">
          <button
            type="button"
            onClick={handleExportReport}
            className="px-3.5 py-2 bg-white hover:bg-slate-50 text-slate-700 border border-slate-200 text-xs font-bold rounded-xl shadow-2xs transition-colors flex items-center gap-1.5"
          >
            <span>📥</span>
            <span>Xuất báo cáo</span>
          </button>

          <button
            type="button"
            onClick={() => fetchPartners(true)}
            disabled={loading}
            className="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold rounded-xl shadow-xs transition-colors flex items-center gap-1.5 disabled:opacity-60"
          >
            <span>🔄</span>
            <span>{loading ? "Đang tải..." : "Làm mới dữ liệu"}</span>
          </button>
        </div>
      </div>

      {/* B. 5 Thẻ thống kê */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3.5">
        {[
          {
            key: "ALL",
            title: "Tổng hồ sơ đối tác",
            value: stats.total,
            desc: "Tổng đối tác đăng ký",
            icon: "🏢",
            accent: "border-slate-200/80",
            valCls: "text-slate-900",
          },
          {
            key: "PENDING",
            title: "Chờ thẩm định",
            value: stats.pending,
            desc: "Cần xác minh pháp lý",
            icon: "⏳",
            accent: "border-blue-200/80",
            valCls: "text-blue-600",
          },
          {
            key: "APPROVED",
            title: "Đã phê duyệt",
            value: stats.approved,
            desc: "Được phép kinh doanh",
            icon: "✅",
            accent: "border-emerald-200/80",
            valCls: "text-emerald-600",
          },
          {
            key: "NEEDS_REVISION",
            title: "Yêu cầu bổ sung",
            value: stats.needsRevision,
            desc: "Chờ đối tác nộp lại",
            icon: "📝",
            accent: "border-amber-200/80",
            valCls: "text-amber-600",
          },
          {
            key: "REJECTED",
            title: "Đã từ chối",
            value: stats.rejected,
            desc: "Hồ sơ không đạt chuẩn",
            icon: "🚫",
            accent: "border-rose-200/80",
            valCls: "text-rose-600",
          },
        ].map((card) => {
          const active = statusFilter === card.key;
          return (
            <button
              key={card.key}
              type="button"
              onClick={() => {
                setStatusFilter(card.key);
                setCurrentPage(1);
              }}
              className={`text-left bg-white p-4 rounded-2xl border shadow-2xs transition-all hover:shadow-sm ${
                active ? "ring-2 ring-blue-600 border-blue-500" : card.accent
              }`}
            >
              <div className="flex items-center justify-between mb-2">
                <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider">
                  {card.title}
                </span>
                <span className="text-base">{card.icon}</span>
              </div>
              <div className={`text-2xl font-black ${card.valCls}`}>{card.value}</div>
              <div className="text-[11px] text-slate-400 mt-1">{card.desc}</div>
            </button>
          );
        })}
      </div>

      {/* C. Bộ lọc nâng cao */}
      <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs space-y-3 text-xs">
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-6 gap-3">
          {/* Search */}
          <div className="lg:col-span-2 relative">
            <span className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none text-slate-400">
              🔍
            </span>
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => {
                setSearchQuery(e.target.value);
                setCurrentPage(1);
              }}
              placeholder="Tìm theo tên đối tác, mã hồ sơ, mã số thuế..."
              className="w-full pl-8 pr-3 py-2 bg-slate-50 border border-slate-200 rounded-xl focus:outline-none focus:ring-2 focus:ring-blue-500/20 text-slate-800"
            />
          </div>

          {/* Status Filter */}
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value);
              setCurrentPage(1);
            }}
            aria-label="Lọc trạng thái hồ sơ"
            className="px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl text-slate-700 font-semibold focus:outline-none focus:ring-2 focus:ring-blue-500/20"
          >
            <option value="ALL">Tất cả trạng thái ({applications.length})</option>
            <option value="PENDING">Chờ thẩm định</option>
            <option value="APPROVED">Đã phê duyệt</option>
            <option value="NEEDS_REVISION">Yêu cầu bổ sung</option>
            <option value="REJECTED">Đã từ chối</option>
          </select>

          {/* Business Type Filter */}
          <select
            value={businessTypeFilter}
            onChange={(e) => {
              setBusinessTypeFilter(e.target.value);
              setCurrentPage(1);
            }}
            aria-label="Lọc loại hình kinh doanh"
            className="px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl text-slate-700 font-semibold focus:outline-none focus:ring-2 focus:ring-blue-500/20"
          >
            <option value="ALL">Tất cả loại hình</option>
            <option value="Doanh nghiệp">Doanh nghiệp</option>
            <option value="Hộ kinh doanh">Hộ kinh doanh</option>
            <option value="Cá nhân kinh doanh">Cá nhân kinh doanh</option>
          </select>

          {/* Region Filter */}
          <select
            value={regionFilter}
            onChange={(e) => {
              setRegionFilter(e.target.value);
              setCurrentPage(1);
            }}
            aria-label="Lọc theo khu vực"
            className="px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl text-slate-700 font-semibold focus:outline-none focus:ring-2 focus:ring-blue-500/20"
          >
            <option value="ALL">Tất cả khu vực</option>
            {availableRegions.map((r) => (
              <option key={r} value={r}>
                {r}
              </option>
            ))}
          </select>

          {/* Date & Clear Filter */}
          <div className="flex items-center gap-2">
            <input
              type="date"
              value={dateFilter}
              onChange={(e) => {
                setDateFilter(e.target.value);
                setCurrentPage(1);
              }}
              aria-label="Lọc theo ngày nộp"
              className="w-full px-2.5 py-2 bg-slate-50 border border-slate-200 rounded-xl text-slate-700 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
            />
            <button
              type="button"
              onClick={handleClearFilters}
              title="Xóa bộ lọc"
              className="px-3 py-2 rounded-xl bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold shrink-0 transition-colors"
            >
              Xóa lọc
            </button>
          </div>
        </div>

        {/* Counter & Sorting Bar */}
        <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-slate-100 text-[11px] text-slate-500">
          <div>
            Hiển thị <strong>{paginatedApplications.length}</strong> /{" "}
            <strong>{filteredApplications.length}</strong> hồ sơ đối tác phù hợp
          </div>
          <div className="flex items-center gap-3">
            <div className="flex items-center gap-1.5">
              <span>Độ hoàn thiện:</span>
              <select
                value={docCompletenessFilter}
                onChange={(e) => setDocCompletenessFilter(e.target.value)}
                aria-label="Lọc theo mức độ hoàn thiện hồ sơ"
                className="px-2 py-1 rounded-lg bg-slate-50 border border-slate-200 text-slate-700 font-bold"
              >
                <option value="ALL">Tất cả</option>
                <option value="FULL">Đầy đủ 4/4 tài liệu</option>
                <option value="INCOMPLETE">Thiếu tài liệu</option>
              </select>
            </div>
            <div className="flex items-center gap-1.5">
              <span>Sắp xếp:</span>
              <select
                value={sortBy}
                onChange={(e) => setSortBy(e.target.value as any)}
                aria-label="Sắp xếp danh sách"
                className="px-2 py-1 rounded-lg bg-slate-50 border border-slate-200 text-slate-700 font-bold"
              >
                <option value="newest">Ngày gửi: Mới nhất</option>
                <option value="oldest">Ngày gửi: Cũ nhất</option>
                <option value="name_asc">Tên đối tác: A → Z</option>
                <option value="progress">Tiến độ tài liệu</option>
              </select>
            </div>
          </div>
        </div>
      </div>

      {/* D. Bảng danh sách hồ sơ đối tác */}
      <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs overflow-hidden">
        {paginatedApplications.length === 0 ? (
          <div className="p-12 text-center space-y-3">
            <div className="text-3xl">🏢</div>
            <div className="text-sm font-black text-slate-800">
              Không tìm thấy hồ sơ đối tác nào phù hợp
            </div>
            <p className="text-xs text-slate-500 max-w-md mx-auto">
              Thử điều chỉnh từ khóa tìm kiếm hoặc chọn "Tất cả trạng thái" để xem toàn bộ hồ sơ đối tác.
            </p>
            <button
              type="button"
              onClick={handleClearFilters}
              className="px-4 py-2 rounded-xl bg-blue-600 text-white text-xs font-bold"
            >
              Xóa bộ lọc
            </button>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-slate-50/80 border-b border-slate-200/70 text-[11px] font-bold text-slate-400 uppercase tracking-wider">
                <tr>
                  <th className="py-3.5 px-4">Mã hồ sơ</th>
                  <th className="py-3.5 px-4">Đối tác</th>
                  <th className="py-3.5 px-4">Loại hình</th>
                  <th className="py-3.5 px-4">Khu vực</th>
                  <th className="py-3.5 px-4">Ngày đăng ký &amp; SLA</th>
                  <th className="py-3.5 px-4">Tiến độ</th>
                  <th className="py-3.5 px-4">Trạng thái</th>
                  <th className="py-3.5 px-4 text-right">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {paginatedApplications.map((app) => {
                  const badge = getPartnerStatusBadge(app.status);

                  return (
                    <tr
                      key={app.id}
                      onClick={() => handleOpenDetail(app)}
                      className="hover:bg-slate-50/80 transition-colors cursor-pointer"
                    >
                      {/* Mã hồ sơ */}
                      <td className="py-3.5 px-4">
                        <span className="font-mono font-bold text-blue-700 bg-blue-50 px-2.5 py-1 rounded-md border border-blue-200/80">
                          {app.code}
                        </span>
                      </td>

                      {/* Đối tác */}
                      <td className="py-3.5 px-4">
                        <div className="font-bold text-slate-900">{app.companyName}</div>
                        <div className="text-[11px] text-slate-500 mt-0.5">
                          Đại diện: <strong>{app.repName}</strong> • {app.email}
                        </div>
                      </td>

                      {/* Loại hình */}
                      <td className="py-3.5 px-4">
                        <span className="font-semibold text-slate-700">{app.businessType}</span>
                        <div className="text-[10px] text-slate-400">{app.category}</div>
                      </td>

                      {/* Khu vực */}
                      <td className="py-3.5 px-4">
                        <div className="font-bold text-slate-800">{app.province}</div>
                        <div className="text-[11px] text-slate-400 line-clamp-1 max-w-[150px]">
                          {app.address}
                        </div>
                      </td>

                      {/* Ngày đăng ký & SLA */}
                      <td className="py-3.5 px-4">
                        <div className="font-mono text-slate-700">{app.submittedAt}</div>
                        {app.status === "PENDING" && (
                          <div className="mt-0.5">
                            {app.isOverdue ? (
                              <span className="text-[10px] font-bold text-rose-600 bg-rose-50 px-2 py-0.5 rounded border border-rose-200">
                                Quá hạn SLA 24h
                              </span>
                            ) : (
                              <span className="text-[10px] font-bold text-blue-600 bg-blue-50 px-2 py-0.5 rounded border border-blue-200">
                                Còn {app.slaHoursLeft}h SLA
                              </span>
                            )}
                          </div>
                        )}
                      </td>

                      {/* Tiến độ */}
                      <td className="py-3.5 px-4">
                        <div className="flex items-center gap-2">
                          <span className="font-bold text-slate-700">{app.legalCount}</span>
                        </div>
                        <div className="w-20 h-1.5 bg-slate-200 rounded-full mt-1.5 overflow-hidden">
                          <div
                            className="h-full bg-blue-600 rounded-full"
                            style={{ width: `${Math.min(100, app.legalScore)}%` }}
                          />
                        </div>
                      </td>

                      {/* Trạng thái */}
                      <td className="py-3.5 px-4">
                        <span
                          className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-[10px] font-bold border ${badge.bg}`}
                        >
                          <span className={`w-1.5 h-1.5 rounded-full ${badge.dot}`} />
                          {badge.label}
                        </span>
                      </td>

                      {/* Thao tác */}
                      <td
                        className="py-3.5 px-4 text-right"
                        onClick={(e) => e.stopPropagation()}
                      >
                        <button
                          type="button"
                          onClick={() => handleOpenDetail(app)}
                          className="px-3 py-1.5 rounded-xl bg-blue-50 hover:bg-blue-600 text-blue-700 hover:text-white border border-blue-200 text-xs font-bold transition-colors"
                        >
                          Xem chi tiết
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}

        {/* Pagination Footer */}
        {filteredApplications.length > 0 && (
          <div className="px-4 py-3 bg-slate-50/60 border-t border-slate-200/70 flex items-center justify-between text-xs text-slate-500">
            <div>
              Trang <strong>{currentPage}</strong> / <strong>{totalPages}</strong> (Tổng{" "}
              {filteredApplications.length} hồ sơ đối tác)
            </div>
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                disabled={currentPage <= 1}
                onClick={() => setCurrentPage((p) => Math.max(1, p - 1))}
                className="px-2.5 py-1 rounded-lg bg-white border border-slate-200 text-slate-700 font-bold disabled:opacity-40"
              >
                ← Trước
              </button>
              {Array.from({ length: totalPages }, (_, i) => i + 1).map((page) => (
                <button
                  key={page}
                  type="button"
                  onClick={() => setCurrentPage(page)}
                  className={`px-2.5 py-1 rounded-lg font-bold ${
                    page === currentPage
                      ? "bg-blue-600 text-white"
                      : "bg-white border border-slate-200 text-slate-700 hover:bg-slate-100"
                  }`}
                >
                  {page}
                </button>
              ))}
              <button
                type="button"
                disabled={currentPage >= totalPages}
                onClick={() => setCurrentPage((p) => Math.min(totalPages, p + 1))}
                className="px-2.5 py-1 rounded-lg bg-white border border-slate-200 text-slate-700 font-bold disabled:opacity-40"
              >
                Sau →
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};

export default AdminPartnersPage;
