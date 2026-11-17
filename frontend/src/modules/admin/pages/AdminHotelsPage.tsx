import React, { useState, useEffect, useMemo } from "react";
import adminApi from "../services/adminApi";
import { toast } from "react-toastify";

// ── Types ────────────────────────────────────────────────────────────────────

export type HotelOnboardingStatus = "PENDING" | "APPROVED" | "NEEDS_REVISION" | "REJECTED";

export type DocCheckStatus = "UNCHECKED" | "VALID" | "INVALID" | "NEEDS_REVISION";

export type ChecklistItemStatus = "UNCHECKED" | "VALID" | "INVALID";

export interface RoomTypeSummary {
  id: string;
  name: string;
  bedType: string;
  maxGuests: number;
  sizeSqm: number;
  totalRooms: number;
  basePrice: number;
}

export interface HotelImageItem {
  id: string;
  url: string;
  caption: string;
  category: string;
  isPrimary: boolean;
}

export interface HotelAmenityItem {
  id: string;
  name: string;
  category: string;
  icon: string;
}

export interface HotelPolicyInfo {
  checkInFrom: string;
  checkInUntil: string;
  checkOutUntil: string;
  freeCancelBeforeHours: number;
  cancellationFeePercent: number;
  allowPayAtHotel: boolean;
  refundable: boolean;
  ageRestriction: string;
  childPolicy: string;
  petPolicy: string;
  smokingPolicy: string;
  otherRules: string;
}

export interface LegalDocItem {
  id: string;
  name: string;
  docType: string;
  uploadedAt: string;
  fileName: string;
  fileFormat: "PDF" | "JPG" | "PNG";
  fileUrl: string;
  status: DocCheckStatus;
  required: boolean;
  adminNote: string;
}

export interface ReviewHistoryItem {
  id: string;
  timestamp: string;
  actorName: string;
  actorRole: string;
  action: string;
  previousStatus?: string;
  newStatus: string;
  reason?: string;
  note?: string;
}

export interface HotelOnboardingRecord {
  id: number | string;
  code: string;
  name: string;
  propertyType: string;
  starRating: number;
  description: string;
  phone: string;
  email: string;
  taxCode: string;
  city: string;
  district: string;
  address: string;
  latitude: number;
  longitude: number;
  thumbnailUrl: string;
  partnerId: string;
  partnerCode: string;
  partnerName: string;
  partnerRepName: string;
  partnerEmail: string;
  partnerPhone: string;
  partnerStatus: string;
  roomTypesCount: number;
  totalKeys: number;
  minPrice: number;
  status: HotelOnboardingStatus;
  submittedAt: string;
  reviewedAt?: string;
  reviewedBy?: string;
  rejectionReason?: string;
  revisionNote?: string;
  roomTypes: RoomTypeSummary[];
  images: HotelImageItem[];
  amenities: HotelAmenityItem[];
  policy: HotelPolicyInfo;
  legalDocs: LegalDocItem[];
  history: ReviewHistoryItem[];
}

export interface ChecklistCriterion {
  key: string;
  label: string;
  description: string;
  required: boolean;
  tabTarget: DetailTabKey;
}

type DetailTabKey =
  | "overview"
  | "info"
  | "images"
  | "amenities"
  | "policy"
  | "legal"
  | "history";

const CHECKLIST_CRITERIA: ChecklistCriterion[] = [
  {
    key: "hotel_info",
    label: "Thông tin khách sạn hợp lệ",
    description: "Tên thương mại, loại hình lưu trú, mô tả, hotline lễ tân và hạng sao đề xuất rõ ràng.",
    required: true,
    tabTarget: "info",
  },
  {
    key: "partner_info",
    label: "Thông tin Partner chính xác",
    description: "Pháp nhân sở hữu, mã số thuế và thông tin người đại diện trùng khớp với hồ sơ đối tác.",
    required: true,
    tabTarget: "info",
  },
  {
    key: "location_info",
    label: "Địa chỉ và vị trí chính xác",
    description: "Tỉnh/thành phố, quận/huyện, địa chỉ chi tiết và tọa độ GPS định vị đúng trên bản đồ.",
    required: true,
    tabTarget: "info",
  },
  {
    key: "images_quality",
    label: "Hình ảnh phù hợp",
    description: "Ảnh đại diện, ngoại cảnh, sảnh lễ tân và phòng nghỉ sắc nét, không chứa watermark sai quy định.",
    required: true,
    tabTarget: "images",
  },
  {
    key: "amenities_complete",
    label: "Tiện nghi và dịch vụ đầy đủ",
    description: "Danh mục tiện nghi khai báo đúng với thực tế cơ sở vật chất và phân hạng sao.",
    required: true,
    tabTarget: "amenities",
  },
  {
    key: "policy_clear",
    label: "Chính sách khách sạn rõ ràng",
    description: "Giờ nhận/trả phòng, quy định hủy phòng, phụ thu trẻ em và quy định nội khu minh bạch.",
    required: true,
    tabTarget: "policy",
  },
  {
    key: "legal_verified",
    label: "Hồ sơ pháp lý đã kiểm tra",
    description: "Giấy phép ĐKKD, PCCC, ANTT và Mã số thuế đã được đối chiếu hợp lệ.",
    required: true,
    tabTarget: "legal",
  },
];

const REVISION_CATEGORY_OPTIONS = [
  "Thông tin cơ bản & Mô tả khách sạn",
  "Địa chỉ & Tọa độ vị trí GPS",
  "Hình ảnh khách sạn (độ phân giải / thiếu góc chụp)",
  "Tiện nghi & Dịch vụ khai báo",
  "Chính sách nhận/trả phòng & Hủy phòng",
  "Giấy chứng nhận Đăng ký kinh doanh",
  "Hồ sơ Phòng cháy chữa cháy (PCCC)",
  "Giấy chứng nhận An ninh trật tự (ANTT)",
  "Giấy chứng nhận Xếp hạng sao",
];

const REJECTION_REASON_PRESETS = [
  "Hồ sơ pháp lý (ĐKKD / PCCC / ANTT) không hợp lệ hoặc hết hiệu lực",
  "Thông tin cơ sở lưu trú không có thật hoặc sai lệch nghiêm trọng so với thực tế",
  "Hình ảnh vi phạm bản quyền hoặc sử dụng hình ảnh của cơ sở lưu trú khác",
  "Cơ sở lưu trú không đáp ứng tiêu chuẩn an toàn và chất lượng tối thiểu của MeGo",
  "Đối tác vi phạm điều khoản hợp tác thương mại trên nền tảng MeGo",
];

// ── Fallback Rich Data (used if API is unreachable or missing fields) ─────────

const FALLBACK_HOTELS: HotelOnboardingRecord[] = [
  {
    id: 101,
    code: "#HTL-00101",
    name: "Seaside Paradise Boutique Hotel",
    propertyType: "Boutique Hotel",
    starRating: 4,
    description:
      "Seaside Paradise Boutique Hotel tọa lạc ngay trục đường biển Võ Nguyên Giáp, cách bãi tắm Mỹ Khê 80m. Khách sạn mang phong cách kiến trúc Địa Trung Hải kết hợp nội thất mây tre tự nhiên bản địa, sở hữu hồ bơi vô cực tầng thượng ngắm trọn bán đảo Sơn Trà.",
    phone: "0236 3889 901",
    email: "reservation@seasideparadise.vn",
    taxCode: "0401992831",
    city: "Đà Nẵng",
    district: "Quận Sơn Trà",
    address: "128 Võ Nguyên Giáp, Phường Phước Mỹ, Quận Sơn Trà, Đà Nẵng",
    latitude: 16.0618,
    longitude: 108.2455,
    thumbnailUrl: "https://images.unsplash.com/photo-1566073771259-6a8506099945?w=1000&auto=format&fit=crop&q=80",
    partnerId: "PT-0005",
    partnerCode: "PT-0005",
    partnerName: "Công ty TNHH Du lịch Biển Xanh Đà Nẵng",
    partnerRepName: "Phạm Quốc Bảo",
    partnerEmail: "partner.pending@mego.vn",
    partnerPhone: "0938 111 222",
    partnerStatus: "PENDING",
    roomTypesCount: 3,
    totalKeys: 45,
    minPrice: 1250000,
    status: "PENDING",
    submittedAt: "2026-11-16 09:30",
    roomTypes: [
      { id: "RT-101", name: "Deluxe Ocean View", bedType: "1 Giường King", maxGuests: 2, sizeSqm: 36, totalRooms: 20, basePrice: 1250000 },
      { id: "RT-102", name: "Premier Family Suite", bedType: "2 Giường Queen", maxGuests: 4, sizeSqm: 58, totalRooms: 15, basePrice: 2150000 },
      { id: "RT-103", name: "Penthouse Pool Terrace", bedType: "1 Giường Super King", maxGuests: 2, sizeSqm: 85, totalRooms: 10, basePrice: 3600000 },
    ],
    images: [
      { id: "IMG-1", url: "https://images.unsplash.com/photo-1566073771259-6a8506099945?w=1000&auto=format&fit=crop&q=80", caption: "Phối cảnh tổng thể mặt tiền & hồ bơi", category: "Ảnh đại diện", isPrimary: true },
      { id: "IMG-2", url: "https://images.unsplash.com/photo-1582719508461-905c673771fd?w=1000&auto=format&fit=crop&q=80", caption: "Kiến trúc bên ngoài khách sạn nhìn từ biển Mỹ Khê", category: "Ảnh bên ngoài khách sạn", isPrimary: false },
      { id: "IMG-3", url: "https://images.unsplash.com/photo-1590490360182-c33d57733427?w=1000&auto=format&fit=crop&q=80", caption: "Sảnh lễ tân & Lounge đón khách", category: "Ảnh sảnh lễ tân", isPrimary: false },
      { id: "IMG-4", url: "https://images.unsplash.com/photo-1611892440504-42a792e24d32?w=1000&auto=format&fit=crop&q=80", caption: "Không gian phòng Deluxe Ocean View", category: "Ảnh phòng nghỉ", isPrimary: false },
      { id: "IMG-5", url: "https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?w=1000&auto=format&fit=crop&q=80", caption: "Nhà hàng hải sản Coral Bistro tầng 2", category: "Ảnh nhà hàng", isPrimary: false },
      { id: "IMG-6", url: "https://images.unsplash.com/photo-1540555700478-4be289fbecef?w=1000&auto=format&fit=crop&q=80", caption: "Hồ bơi vô cực & Sky Bar tầng thượng", category: "Ảnh hồ bơi và tiện ích", isPrimary: false },
    ],
    amenities: [
      { id: "AM-1", name: "Wi-Fi tốc độ cao miễn phí", category: "Tiện nghi chung", icon: "📶" },
      { id: "AM-2", name: "Điều hòa trung tâm & Lọc không khí", category: "Tiện nghi chung", icon: "❄️" },
      { id: "AM-3", name: "Bãi đỗ xe ô tô miễn phí", category: "Tiện nghi chung", icon: "🚗" },
      { id: "AM-4", name: "Nhà hàng buffet sáng Á - Âu", category: "Ăn uống", icon: "🍽️" },
      { id: "AM-5", name: "Rooftop Sky Bar & Cocktail", category: "Ăn uống", icon: "🍸" },
      { id: "AM-6", name: "Hồ bơi vô cực ngoài trời", category: "Giải trí", icon: "🏊" },
      { id: "AM-7", name: "Phòng tập Gym & Yoga hướng biển", category: "Thể thao và sức khỏe", icon: "🏋️" },
      { id: "AM-8", name: "Spa & Trị liệu thảo dược", category: "Thể thao và sức khỏe", icon: "💆" },
      { id: "AM-9", name: "Lễ tân & Bảo vệ trực 24/7", category: "Dịch vụ lễ tân", icon: "🛎️" },
      { id: "AM-10", name: "Dịch vụ đưa đón sân bay Đà Nẵng", category: "Tiện ích khác", icon: "🚐" },
    ],
    policy: {
      checkInFrom: "14:00",
      checkInUntil: "23:30",
      checkOutUntil: "12:00",
      freeCancelBeforeHours: 48,
      cancellationFeePercent: 50,
      allowPayAtHotel: true,
      refundable: true,
      ageRestriction: "Người nhận phòng chính phải từ đủ 18 tuổi trở lên và xuất trình CCCD/Hộ chiếu hợp lệ.",
      childPolicy: "Miễn phí tối đa 02 trẻ em dưới 6 tuổi ngủ chung giường với bố mẹ. Trẻ từ 6–11 tuổi phụ thu ăn sáng 180.000đ/trẻ/đêm.",
      petPolicy: "Không cho phép mang theo thú cưng (chó, mèo, vật nuôi) vào khuôn viên khách sạn.",
      smokingPolicy: "100% phòng nghỉ không hút thuốc. Chỉ hút thuốc tại khu vực quy định ngoài trời.",
      otherRules: "Vui lòng xuất trình giấy tờ tùy thân có ảnh khi làm thủ tục Check-in. Đặt cọc 500.000đ/phòng cho chi phí phát sinh minibar.",
    },
    legalDocs: [
      {
        id: "DOC-101-1",
        name: "Giấy chứng nhận Đăng ký kinh doanh",
        docType: "BUSINESS_LICENSE",
        uploadedAt: "2026-11-16 09:15",
        fileName: "GPKD_Seaside_Paradise_0401992831.pdf",
        fileFormat: "PDF",
        fileUrl: "https://images.unsplash.com/photo-1554224155-6726b3ff858f?w=1000&auto=format&fit=crop&q=80",
        status: "VALID",
        required: true,
        adminNote: "Đã đối chiếu mã số doanh nghiệp trên Cổng thông tin quốc gia.",
      },
      {
        id: "DOC-101-2",
        name: "Giấy chứng nhận Đăng ký Mã số thuế",
        docType: "TAX_CERTIFICATE",
        uploadedAt: "2026-11-16 09:16",
        fileName: "MST_0401992831.pdf",
        fileFormat: "PDF",
        fileUrl: "https://images.unsplash.com/photo-1450133064473-71024230f91b?w=1000&auto=format&fit=crop&q=80",
        status: "VALID",
        required: true,
        adminNote: "Trạng thái MST đang hoạt động bình thường.",
      },
      {
        id: "DOC-101-3",
        name: "Giấy chứng nhận đủ điều kiện An ninh, Trật tự",
        docType: "SECURITY_CERTIFICATE",
        uploadedAt: "2026-11-16 09:18",
        fileName: "ANTT_Seaside_Paradise_2026.pdf",
        fileFormat: "PDF",
        fileUrl: "https://images.unsplash.com/photo-1589829545856-d10d557cf95f?w=1000&auto=format&fit=crop&q=80",
        status: "UNCHECKED",
        required: true,
        adminNote: "Cần kiểm tra thời hạn hiệu lực con dấu Công an Quận Sơn Trà.",
      },
      {
        id: "DOC-101-4",
        name: "Biên bản nghiệm thu Phòng cháy chữa cháy (PCCC)",
        docType: "FIRE_SAFETY",
        uploadedAt: "2026-11-16 09:20",
        fileName: "NghiemThu_PCCC_Seaside_2026.pdf",
        fileFormat: "PDF",
        fileUrl: "https://images.unsplash.com/photo-1568667256549-094345857637?w=1000&auto=format&fit=crop&q=80",
        status: "UNCHECKED",
        required: true,
        adminNote: "Kiểm tra phụ lục hệ thống báo cháy tự động 12 tầng.",
      },
      {
        id: "DOC-101-5",
        name: "Quyết định công nhận Hạng sao cơ sở lưu trú (4 Sao)",
        docType: "STAR_RATING_DECISION",
        uploadedAt: "2026-11-16 09:22",
        fileName: "QuyetDinh_4Sao_SoDuLich_DaNang.jpg",
        fileFormat: "JPG",
        fileUrl: "https://images.unsplash.com/photo-1566073771259-6a8506099945?w=1000&auto=format&fit=crop&q=80",
        status: "UNCHECKED",
        required: false,
        adminNote: "Khách sạn đề xuất hiển thị 4 sao trên MeGo.",
      },
    ],
    history: [
      {
        id: "HIST-101-1",
        timestamp: "2026-11-16 09:30",
        actorName: "Phạm Quốc Bảo (Partner)",
        actorRole: "PARTNER",
        action: "Gửi hồ sơ đăng ký khách sạn lên hệ thống MeGo",
        newStatus: "PENDING",
        note: "Hoàn tất 100% thông tin cơ sở lưu trú, tải lên 5 tài liệu pháp lý và 6 album ảnh.",
      },
    ],
  },
  {
    id: 1,
    code: "#HTL-00001",
    name: "Sunrise Beach Resort & Spa Đà Nẵng",
    propertyType: "Resort nghỉ dưỡng 5 sao",
    starRating: 5,
    description:
      "Sunrise Beach Resort & Spa Đà Nẵng trải dài trên bãi biển Non Nước tuyệt đẹp với 120 phòng nghỉ và biệt thự hướng biển. Khu nghỉ dưỡng tích hợp tổ hợp hội nghị quốc tế 500 khách, 2 hồ bơi tràn viền và khu trị liệu khoáng nóng chuẩn Nhật Bản.",
    phone: "0236 3958 888",
    email: "booking@sunrise-danang.vn",
    taxCode: "0401558900",
    city: "Đà Nẵng",
    district: "Quận Ngũ Hành Sơn",
    address: "88 Trường Sa, Phường Hòa Hải, Quận Ngũ Hành Sơn, Đà Nẵng",
    latitude: 16.0125,
    longitude: 108.2611,
    thumbnailUrl: "https://images.unsplash.com/photo-1571896349842-33c89424de2d?w=1000&auto=format&fit=crop&q=80",
    partnerId: "PT-0003",
    partnerCode: "PT-0003",
    partnerName: "Tập đoàn Sunrise & Furama Hospitality",
    partnerRepName: "Lê Hoàng Bách",
    partnerEmail: "partner@mego.vn",
    partnerPhone: "0905 888 999",
    partnerStatus: "APPROVED",
    roomTypesCount: 4,
    totalKeys: 120,
    minPrice: 2450000,
    status: "APPROVED",
    submittedAt: "2026-11-02 10:15",
    reviewedAt: "2026-11-03 14:20",
    reviewedBy: "Vũ Hoàng Nam (Admin)",
    roomTypes: [
      { id: "RT-1", name: "Grand Deluxe Garden View", bedType: "1 Giường King", maxGuests: 2, sizeSqm: 45, totalRooms: 50, basePrice: 2450000 },
      { id: "RT-2", name: "Premier Ocean Panorama", bedType: "1 Giường King / 2 Twin", maxGuests: 2, sizeSqm: 55, totalRooms: 40, basePrice: 3200000 },
      { id: "RT-3", name: "Executive Ocean Suite", bedType: "1 Giường Super King", maxGuests: 3, sizeSqm: 78, totalRooms: 20, basePrice: 4800000 },
      { id: "RT-4", name: "Beachfront Pool Villa 2BR", bedType: "2 Giường King", maxGuests: 4, sizeSqm: 180, totalRooms: 10, basePrice: 9500000 },
    ],
    images: [
      { id: "IMG-201", url: "https://images.unsplash.com/photo-1571896349842-33c89424de2d?w=1000&auto=format&fit=crop&q=80", caption: "Toàn cảnh khu nghỉ dưỡng Sunrise Beach Resort từ trên cao", category: "Ảnh đại diện", isPrimary: true },
      { id: "IMG-202", url: "https://images.unsplash.com/photo-1540555700478-4be289fbecef?w=1000&auto=format&fit=crop&q=80", caption: "Khu biệt thự biển & Bãi cát riêng", category: "Ảnh bên ngoài khách sạn", isPrimary: false },
      { id: "IMG-203", url: "https://images.unsplash.com/photo-1566073771259-6a8506099945?w=1000&auto=format&fit=crop&q=80", caption: "Sảnh chính Grand Lobby", category: "Ảnh sảnh lễ tân", isPrimary: false },
      { id: "IMG-204", url: "https://images.unsplash.com/photo-1582719478250-c89cae4dc85b?w=1000&auto=format&fit=crop&q=80", caption: "Phòng Premier Ocean Panorama", category: "Ảnh phòng nghỉ", isPrimary: false },
      { id: "IMG-205", url: "https://images.unsplash.com/photo-1555396273-367ea4eb4db5?w=1000&auto=format&fit=crop&q=80", caption: "Nhà hàng Lotus Fine Dining", category: "Ảnh nhà hàng", isPrimary: false },
      { id: "IMG-206", url: "https://images.unsplash.com/photo-1544161515-4ab6ce6db874?w=1000&auto=format&fit=crop&q=80", caption: "Hồ bơi vô cực & Khu Onsen Spa", category: "Ảnh hồ bơi và tiện ích", isPrimary: false },
    ],
    amenities: [
      { id: "AM-21", name: "Wi-Fi cáp quang miễn phí toàn khu", category: "Tiện nghi chung", icon: "📶" },
      { id: "AM-22", name: "Bãi biển riêng dài 400m", category: "Giải trí", icon: "🏖️" },
      { id: "AM-23", name: "2 Hồ bơi vô cực hướng biển", category: "Giải trí", icon: "🏊" },
      { id: "AM-24", name: "Hệ thống 3 Nhà hàng & Beach Club", category: "Ăn uống", icon: "🍽️" },
      { id: "AM-25", name: "Trung tâm Onsen & Wellness Spa", category: "Thể thao và sức khỏe", icon: "💆" },
      { id: "AM-26", name: "Sân Tennis & Phòng Gym 24/7", category: "Thể thao và sức khỏe", icon: "🎾" },
      { id: "AM-27", name: "Lễ tân & Quản gia riêng 24/7", category: "Dịch vụ lễ tân", icon: "🛎️" },
      { id: "AM-28", name: "Xe Limousine đưa đón sân bay", category: "Tiện ích khác", icon: "🚘" },
    ],
    policy: {
      checkInFrom: "15:00",
      checkInUntil: "23:59",
      checkOutUntil: "12:00",
      freeCancelBeforeHours: 72,
      cancellationFeePercent: 100,
      allowPayAtHotel: true,
      refundable: true,
      ageRestriction: "Khách nhận phòng phải từ 18 tuổi trở lên.",
      childPolicy: "Trẻ em dưới 6 tuổi miễn phí hoàn toàn. Trẻ từ 6–11 tuổi phụ thu 350.000đ/đêm bao gồm buffet sáng.",
      petPolicy: "Không nhận vật nuôi.",
      smokingPolicy: "Cấm hút thuốc trong phòng nghỉ và khu vực nhà hàng kín.",
      otherRules: "Đặt cọc 2.000.000đ/đêm đối với hạng Villa khi nhận phòng.",
    },
    legalDocs: [
      { id: "DOC-1-1", name: "Giấy chứng nhận Đăng ký kinh doanh", docType: "BUSINESS_LICENSE", uploadedAt: "2026-11-02 10:00", fileName: "GPKD_Sunrise_Resort_0401558900.pdf", fileFormat: "PDF", fileUrl: "https://images.unsplash.com/photo-1554224155-6726b3ff858f?w=1000&auto=format&fit=crop&q=80", status: "VALID", required: true, adminNote: "Hợp lệ." },
      { id: "DOC-1-2", name: "Giấy chứng nhận Mã số thuế", docType: "TAX_CERTIFICATE", uploadedAt: "2026-11-02 10:02", fileName: "MST_0401558900.pdf", fileFormat: "PDF", fileUrl: "https://images.unsplash.com/photo-1450133064473-71024230f91b?w=1000&auto=format&fit=crop&q=80", status: "VALID", required: true, adminNote: "Hợp lệ." },
      { id: "DOC-1-3", name: "Giấy chứng nhận An ninh, Trật tự", docType: "SECURITY_CERTIFICATE", uploadedAt: "2026-11-02 10:05", fileName: "ANTT_Sunrise_Resort.pdf", fileFormat: "PDF", fileUrl: "https://images.unsplash.com/photo-1589829545856-d10d557cf95f?w=1000&auto=format&fit=crop&q=80", status: "VALID", required: true, adminNote: "Hợp lệ." },
      { id: "DOC-1-4", name: "Biên bản nghiệm thu PCCC", docType: "FIRE_SAFETY", uploadedAt: "2026-11-02 10:08", fileName: "PCCC_Sunrise_Resort.pdf", fileFormat: "PDF", fileUrl: "https://images.unsplash.com/photo-1568667256549-094345857637?w=1000&auto=format&fit=crop&q=80", status: "VALID", required: true, adminNote: "Hợp lệ." },
      { id: "DOC-1-5", name: "Quyết định công nhận Hạng 5 Sao Tổng cục Du lịch", docType: "STAR_RATING_DECISION", uploadedAt: "2026-11-02 10:10", fileName: "QD_5Sao_Sunrise_Resort.jpg", fileFormat: "JPG", fileUrl: "https://images.unsplash.com/photo-1571896349842-33c89424de2d?w=1000&auto=format&fit=crop&q=80", status: "VALID", required: true, adminNote: "Đạt chuẩn 5 sao quốc gia." },
    ],
    history: [
      { id: "HIST-1-1", timestamp: "2026-11-02 10:15", actorName: "Lê Hoàng Bách (Partner)", actorRole: "PARTNER", action: "Gửi hồ sơ đăng ký khách sạn", newStatus: "PENDING", note: "Đầy đủ hồ sơ pháp lý 5 sao." },
      { id: "HIST-1-2", timestamp: "2026-11-03 14:20", actorName: "Vũ Hoàng Nam (Admin)", actorRole: "ADMIN", action: "Phê duyệt hồ sơ khách sạn (APPROVED)", previousStatus: "PENDING", newStatus: "APPROVED", note: "Hồ sơ pháp lý, hình ảnh và chính sách hoàn toàn hợp lệ. Cho phép mở bán trên MeGo." },
    ],
  },
  {
    id: 102,
    code: "#HTL-00102",
    name: "Highland Cloud Eco Lodge Đà Lạt",
    propertyType: "Eco Lodge / Nghỉ dưỡng núi",
    starRating: 4,
    description:
      "Khu nghỉ dưỡng sinh thái nằm giữa rừng thông nguyên sinh đồi Đa Phú, tầm nhìn săn mây toàn cảnh thung lũng đèn Đà Lạt. Gồm 28 căn Bungalow gỗ thông Bắc Âu sử dụng năng lượng mặt trời thân thiện môi trường.",
    phone: "0263 3556 789",
    email: "hello@highlandcloud.vn",
    taxCode: "5801442910",
    city: "Đà Lạt - Lâm Đồng",
    district: "Phường 7, TP. Đà Lạt",
    address: "Đồi Đa Phú, Phường 7, Thành phố Đà Lạt, Lâm Đồng",
    latitude: 11.9785,
    longitude: 108.4215,
    thumbnailUrl: "https://images.unsplash.com/photo-1520250497591-112f2f40a3f4?w=1000&auto=format&fit=crop&q=80",
    partnerId: "PT-0006",
    partnerCode: "PT-0006",
    partnerName: "Công ty CP Sinh thái Cao Nguyên Xanh",
    partnerRepName: "Trần Minh Khoa",
    partnerEmail: "partner@sunrise-danang.vn",
    partnerPhone: "0905 678 910",
    partnerStatus: "APPROVED",
    roomTypesCount: 3,
    totalKeys: 28,
    minPrice: 1550000,
    status: "NEEDS_REVISION",
    submittedAt: "2026-11-12 16:00",
    reviewedAt: "2026-11-14 11:10",
    reviewedBy: "Vũ Hoàng Nam (Admin)",
    revisionNote: "Đề nghị bổ sung Biên bản nghiệm thu PCCC đối với khu Bungalow gỗ rừng thông và cập nhật lại ảnh sảnh lễ tân rõ nét hơn.",
    roomTypes: [
      { id: "RT-201", name: "Pine Forest Wooden Bungalow", bedType: "1 Giường Queen", maxGuests: 2, sizeSqm: 32, totalRooms: 16, basePrice: 1550000 },
      { id: "RT-202", name: "Cloud Hunting Panorama Villa", bedType: "1 Giường King", maxGuests: 2, sizeSqm: 48, totalRooms: 8, basePrice: 2350000 },
      { id: "RT-203", name: "Family Attic Chalet", bedType: "2 Giường King", maxGuests: 4, sizeSqm: 65, totalRooms: 4, basePrice: 3400000 },
    ],
    images: [
      { id: "IMG-301", url: "https://images.unsplash.com/photo-1520250497591-112f2f40a3f4?w=1000&auto=format&fit=crop&q=80", caption: "Toàn cảnh Bungalow săn mây buổi sớm", category: "Ảnh đại diện", isPrimary: true },
      { id: "IMG-302", url: "https://images.unsplash.com/photo-1506744038136-46273834b3fb?w=1000&auto=format&fit=crop&q=80", caption: "Rừng thông bao quanh khu nghỉ dưỡng", category: "Ảnh bên ngoài khách sạn", isPrimary: false },
      { id: "IMG-303", url: "https://images.unsplash.com/photo-1590490360182-c33d57733427?w=1000&auto=format&fit=crop&q=80", caption: "Phòng nghỉ gỗ thông ấm cúng", category: "Ảnh phòng nghỉ", isPrimary: false },
    ],
    amenities: [
      { id: "AM-31", name: "Wi-Fi miễn phí", category: "Tiện nghi chung", icon: "📶" },
      { id: "AM-32", name: "Hệ thống sưởi sàn & Lò sưởi", category: "Tiện nghi chung", icon: "🔥" },
      { id: "AM-33", name: "Quán Cafe săn mây & BBQ tối", category: "Ăn uống", icon: "☕" },
      { id: "AM-34", name: "Bồn tắm gỗ ngâm lá thuốc người Dao", category: "Thể thao và sức khỏe", icon: "🛁" },
    ],
    policy: {
      checkInFrom: "14:00",
      checkInUntil: "22:00",
      checkOutUntil: "11:30",
      freeCancelBeforeHours: 48,
      cancellationFeePercent: 50,
      allowPayAtHotel: true,
      refundable: true,
      ageRestriction: "Từ 18 tuổi trở lên.",
      childPolicy: "Trẻ dưới 6 tuổi miễn phí.",
      petPolicy: "Cho phép thú cưng dưới 7kg (có phụ thu vệ sinh 200.000đ).",
      smokingPolicy: "Tuyệt đối không hút thuốc trong Bungalow gỗ để đảm bảo an toàn PCCC.",
      otherRules: "Giữ yên tĩnh sau 22:30 tại khu vực đồi thông.",
    },
    legalDocs: [
      { id: "DOC-102-1", name: "Giấy chứng nhận Đăng ký kinh doanh", docType: "BUSINESS_LICENSE", uploadedAt: "2026-11-12 15:40", fileName: "GPKD_Highland_Cloud_5801442910.pdf", fileFormat: "PDF", fileUrl: "https://images.unsplash.com/photo-1554224155-6726b3ff858f?w=1000&auto=format&fit=crop&q=80", status: "VALID", required: true, adminNote: "Hợp lệ." },
      { id: "DOC-102-2", name: "Giấy chứng nhận Mã số thuế", docType: "TAX_CERTIFICATE", uploadedAt: "2026-11-12 15:42", fileName: "MST_5801442910.pdf", fileFormat: "PDF", fileUrl: "https://images.unsplash.com/photo-1450133064473-71024230f91b?w=1000&auto=format&fit=crop&q=80", status: "VALID", required: true, adminNote: "Hợp lệ." },
      { id: "DOC-102-3", name: "Giấy chứng nhận An ninh, Trật tự", docType: "SECURITY_CERTIFICATE", uploadedAt: "2026-11-12 15:45", fileName: "ANTT_Highland_Cloud.pdf", fileFormat: "PDF", fileUrl: "https://images.unsplash.com/photo-1589829545856-d10d557cf95f?w=1000&auto=format&fit=crop&q=80", status: "VALID", required: true, adminNote: "Hợp lệ." },
      { id: "DOC-102-4", name: "Hồ sơ Phòng cháy chữa cháy (PCCC)", docType: "FIRE_SAFETY", uploadedAt: "2026-11-12 15:50", fileName: "PCCC_BanScan_ThieuTrang2.pdf", fileFormat: "PDF", fileUrl: "https://images.unsplash.com/photo-1568667256549-094345857637?w=1000&auto=format&fit=crop&q=80", status: "NEEDS_REVISION", required: true, adminNote: "Bản scan bị thiếu trang 2 có chữ ký và dấu mộc đỏ của Phòng Cảnh sát PCCC Lâm Đồng." },
    ],
    history: [
      { id: "HIST-102-1", timestamp: "2026-11-12 16:00", actorName: "Trần Minh Khoa (Partner)", actorRole: "PARTNER", action: "Gửi hồ sơ đăng ký khách sạn", newStatus: "PENDING" },
      { id: "HIST-102-2", timestamp: "2026-11-14 11:10", actorName: "Vũ Hoàng Nam (Admin)", actorRole: "ADMIN", action: "Yêu cầu bổ sung hồ sơ (NEEDS_REVISION)", previousStatus: "PENDING", newStatus: "NEEDS_REVISION", note: "Đề nghị bổ sung Biên bản nghiệm thu PCCC đầy đủ trang dấu mộc và thêm ảnh sảnh lễ tân." },
    ],
  },
  {
    id: 103,
    code: "#HTL-00103",
    name: "Mekong Riverside Homestay & Hostel",
    propertyType: "Homestay / Hostel",
    starRating: 2,
    description:
      "Cơ sở lưu trú nhỏ ven sông, đăng ký 12 phòng ngủ tập thể và phòng đôi giá rẻ.",
    phone: "0977 333 444",
    email: "partner.rejected@mego.vn",
    taxCode: "1800991122",
    city: "Phú Quốc - Kiên Giang",
    district: "Phường Dương Đông",
    address: "Hẻm 42 Nguyễn Trung Trực, Phường Dương Đông, Phú Quốc",
    latitude: 10.2189,
    longitude: 103.9612,
    thumbnailUrl: "https://images.unsplash.com/photo-1555854877-bab0e564b8d5?w=1000&auto=format&fit=crop&q=80",
    partnerId: "PT-0007",
    partnerCode: "PT-0007",
    partnerName: "Hộ kinh doanh Võ Thanh Tùng",
    partnerRepName: "Võ Thanh Tùng",
    partnerEmail: "partner.rejected@mego.vn",
    partnerPhone: "0977 333 444",
    partnerStatus: "REJECTED",
    roomTypesCount: 2,
    totalKeys: 12,
    minPrice: 350000,
    status: "REJECTED",
    submittedAt: "2026-11-08 08:45",
    reviewedAt: "2026-11-09 17:00",
    reviewedBy: "Vũ Hoàng Nam (Admin)",
    rejectionReason: "Giấy chứng nhận ĐKKD đã bị thu hồi; hình ảnh phòng nghỉ sử dụng ảnh stock trên mạng không đúng với cơ sở thực tế.",
    roomTypes: [
      { id: "RT-301", name: "Standard Double Room", bedType: "1 Giường Đôi", maxGuests: 2, sizeSqm: 18, totalRooms: 8, basePrice: 350000 },
      { id: "RT-302", name: "Dormitory 6 Beds", bedType: "Giường tầng", maxGuests: 6, sizeSqm: 28, totalRooms: 4, basePrice: 180000 },
    ],
    images: [
      { id: "IMG-401", url: "https://images.unsplash.com/photo-1555854877-bab0e564b8d5?w=1000&auto=format&fit=crop&q=80", caption: "Ảnh mặt tiền đăng ký", category: "Ảnh đại diện", isPrimary: true },
    ],
    amenities: [
      { id: "AM-41", name: "Wi-Fi miễn phí", category: "Tiện nghi chung", icon: "📶" },
    ],
    policy: {
      checkInFrom: "14:00",
      checkInUntil: "21:00",
      checkOutUntil: "12:00",
      freeCancelBeforeHours: 24,
      cancellationFeePercent: 100,
      allowPayAtHotel: false,
      refundable: false,
      ageRestriction: "Từ 18 tuổi.",
      childPolicy: "Không phù hợp cho trẻ nhỏ.",
      petPolicy: "Không nhận thú cưng.",
      smokingPolicy: "Không hút thuốc.",
      otherRules: "Thanh toán trước 100%.",
    },
    legalDocs: [
      { id: "DOC-103-1", name: "Giấy chứng nhận Đăng ký hộ kinh doanh", docType: "BUSINESS_LICENSE", uploadedAt: "2026-11-08 08:30", fileName: "GPKD_HoKinhDoanh_1800991122.jpg", fileFormat: "JPG", fileUrl: "https://images.unsplash.com/photo-1554224155-6726b3ff858f?w=1000&auto=format&fit=crop&q=80", status: "INVALID", required: true, adminNote: "Mã số hộ kinh doanh không tồn tại hoặc đã ngừng hoạt động." },
      { id: "DOC-103-2", name: "Hồ sơ PCCC", docType: "FIRE_SAFETY", uploadedAt: "2026-11-08 08:35", fileName: "CamKet_PCCC.pdf", fileFormat: "PDF", fileUrl: "https://images.unsplash.com/photo-1568667256549-094345857637?w=1000&auto=format&fit=crop&q=80", status: "INVALID", required: true, adminNote: "Không có xác nhận của cơ quan chức năng." },
    ],
    history: [
      { id: "HIST-103-1", timestamp: "2026-11-08 08:45", actorName: "Võ Thanh Tùng (Partner)", actorRole: "PARTNER", action: "Gửi hồ sơ đăng ký khách sạn", newStatus: "PENDING" },
      { id: "HIST-103-2", timestamp: "2026-11-09 17:00", actorName: "Vũ Hoàng Nam (Admin)", actorRole: "ADMIN", action: "Từ chối hồ sơ khách sạn (REJECTED)", previousStatus: "PENDING", newStatus: "REJECTED", reason: "Giấy chứng nhận ĐKKD không hợp lệ và hình ảnh cơ sở lưu trú không trung thực." },
    ],
  },
];

// ── Helper Functions ─────────────────────────────────────────────────────────

function normalizeStatus(raw?: string): HotelOnboardingStatus {
  if (!raw) return "PENDING";
  const u = raw.toUpperCase();
  if (u === "APPROVED" || u === "LIVE" || u === "ACTIVE") return "APPROVED";
  if (u === "NEEDS_REVISION" || u === "SUSPENDED" || u === "REVISION") return "NEEDS_REVISION";
  if (u === "REJECTED") return "REJECTED";
  return "PENDING";
}

function getStatusBadge(status: HotelOnboardingStatus) {
  switch (status) {
    case "PENDING":
      return {
        label: "Chờ xét duyệt",
        code: "PENDING",
        bg: "bg-amber-50 text-amber-700 border-amber-200",
        dot: "bg-amber-500",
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
        bg: "bg-blue-50 text-blue-700 border-blue-200",
        dot: "bg-blue-500",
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

function getDocStatusBadge(status: DocCheckStatus) {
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

function formatCurrencyVND(amount?: number) {
  if (!amount || isNaN(amount)) return "1.200.000 ₫";
  return amount.toLocaleString("vi-VN") + " ₫";
}

function normalizeHotelFromApi(raw: any, index: number): HotelOnboardingRecord {
  const fallback = FALLBACK_HOTELS[index % FALLBACK_HOTELS.length];
  const status = normalizeStatus(raw.approvalStatus || raw.status);
  const starRating = Number(raw.starRating || fallback.starRating || 4);
  const cityStr: string = raw.city || raw.destinationName || raw.province || fallback.city;
  const addressStr: string = raw.address || fallback.address;
  const addressParts = addressStr.split(",").map((s: string) => s.trim());
  const derivedDistrict =
    raw.district ||
    (addressParts.length >= 2 ? addressParts[addressParts.length - 2] : cityStr);
  const rawDocs = Array.isArray(raw.legalDocs)
    ? raw.legalDocs
    : Array.isArray(raw.documents)
    ? raw.documents
    : fallback.legalDocs;

  return {
    id: raw.id ?? fallback.id,
    code: raw.code || `#HTL-${String(raw.id || index + 1).padStart(5, "0")}`,
    name: raw.name || fallback.name,
    propertyType:
      raw.category ||
      (raw.propertyType === "hotel"
        ? `Khách sạn ${starRating} sao`
        : raw.propertyType === "resort"
        ? `Resort nghỉ dưỡng ${starRating} sao`
        : raw.propertyType === "villa"
        ? `Biệt thự nghỉ dưỡng (Villa)`
        : raw.propertyType || (starRating >= 5 ? "Resort & Khách sạn 5 sao" : "Khách sạn / Boutique Hotel")),
    starRating,
    description: raw.description || fallback.description,
    phone: raw.phone || raw.partnerPhone || fallback.phone,
    email: raw.email || raw.partnerEmail || fallback.email,
    taxCode: raw.taxCode || fallback.taxCode,
    city: cityStr,
    district: derivedDistrict,
    address: addressStr,
    latitude: Number(raw.latitude ?? fallback.latitude),
    longitude: Number(raw.longitude ?? fallback.longitude),
    thumbnailUrl: raw.thumbnailUrl || raw.heroImage || fallback.thumbnailUrl,
    partnerId: raw.partnerId || fallback.partnerId,
    partnerCode: raw.partnerCode || raw.partnerId || fallback.partnerCode,
    partnerName: raw.partnerName || raw.owner || fallback.partnerName,
    partnerRepName: raw.partnerRepName || raw.repName || raw.owner || fallback.partnerRepName,
    partnerEmail: raw.partnerEmail || fallback.partnerEmail,
    partnerPhone: raw.partnerPhone || fallback.partnerPhone,
    partnerStatus: raw.partnerStatus || (status === "APPROVED" ? "APPROVED" : "PENDING"),
    roomTypesCount: Number(raw.roomTypesCount ?? raw.roomTypes?.length ?? fallback.roomTypesCount),
    totalKeys: Number(raw.totalKeys ?? raw.roomCount ?? fallback.totalKeys),
    minPrice: Number(raw.minPrice ?? fallback.minPrice),
    status,
    submittedAt: raw.submittedAt || raw.createdAt || fallback.submittedAt,
    reviewedAt: raw.reviewedAt || fallback.reviewedAt,
    reviewedBy: raw.reviewedBy || fallback.reviewedBy,
    rejectionReason: raw.rejectionReason || raw.rejectReason || fallback.rejectionReason,
    revisionNote: raw.revisionNote || raw.rejectReason || fallback.revisionNote,
    roomTypes:
      Array.isArray(raw.roomTypes) && raw.roomTypes.length > 0
        ? raw.roomTypes.map((rt: any, idx: number) => ({
            id: rt.id ?? `RT-${idx + 1}`,
            name: rt.name || "Deluxe Room",
            bedType: rt.bedType || "1 Giường King",
            maxGuests: Number(rt.maxGuests ?? rt.maxAdults ?? 2),
            sizeSqm: Number(rt.sizeSqm ?? rt.areaM2 ?? 38),
            totalRooms: Number(rt.totalRooms ?? 10),
            basePrice: Number(rt.basePrice ?? 1500000),
          }))
        : fallback.roomTypes,
    images:
      Array.isArray(raw.images) && raw.images.length > 0
        ? raw.images.map((img: any, idx: number) => ({
            id: img.id ?? `IMG-${idx + 1}`,
            url: img.url,
            caption: img.caption || "Hình ảnh khách sạn",
            category: img.category || (img.isPrimary || img.primary ? "Ảnh đại diện" : "Ảnh phòng nghỉ"),
            isPrimary: Boolean(img.isPrimary ?? img.primary ?? idx === 0),
          }))
        : fallback.images,
    amenities: Array.isArray(raw.amenities) && raw.amenities.length > 0 ? raw.amenities : fallback.amenities,
    policy: raw.policy && raw.policy.checkInFrom ? raw.policy : fallback.policy,
    legalDocs: rawDocs.map((d: any, idx: number) => ({
      id: d.id ?? `DOC-${idx + 1}`,
      name: d.name || d.title || "Tài liệu pháp lý",
      docType: d.docType || d.type || "LEGAL_DOC",
      uploadedAt: d.uploadedAt || raw.submittedAt || "16/11/2026",
      fileName: d.fileName || "HoSoPhapLy.pdf",
      status: (d.status as DocCheckStatus) || "UNCHECKED",
      fileFormat: d.fileFormat || d.format || "PDF",
      fileUrl: d.fileUrl || d.url || fallback.legalDocs[0].fileUrl,
      required: Boolean(d.required ?? true),
      adminNote: d.adminNote || d.note || "",
    })),
    history: Array.isArray(raw.history) && raw.history.length > 0 ? raw.history : fallback.history,
  };
}

// ── Main Component ───────────────────────────────────────────────────────────

export const AdminHotelsPage: React.FC = () => {
  const [hotels, setHotels] = useState<HotelOnboardingRecord[]>(FALLBACK_HOTELS);
  const [loading, setLoading] = useState<boolean>(false);

  // List Filters & Pagination
  const [searchQuery, setSearchQuery] = useState<string>("");
  const [statusFilter, setStatusFilter] = useState<string>("ALL");
  const [cityFilter, setCityFilter] = useState<string>("ALL");
  const [dateFilter, setDateFilter] = useState<string>("");
  const [sortBy, setSortBy] = useState<"newest" | "oldest" | "stars_desc" | "name_asc">("newest");
  const [currentPage, setCurrentPage] = useState<number>(1);
  const pageSize = 6;

  // Detail View State
  const [selectedHotelId, setSelectedHotelId] = useState<number | string | null>(null);
  const [activeTab, setActiveTab] = useState<DetailTabKey>("overview");
  const [imageCategoryFilter, setImageCategoryFilter] = useState<string>("ALL");

  // Lightbox State (Tab 3)
  const [lightboxIndex, setLightboxIndex] = useState<number | null>(null);

  // Document Preview Modal State (Tab 6)
  const [previewDoc, setPreviewDoc] = useState<LegalDocItem | null>(null);

  // Admin Checklist per hotelId
  const [checklistsByHotel, setChecklistsByHotel] = useState<
    Record<string, Record<string, ChecklistItemStatus>>
  >({});

  // Action Modals State
  const [showApproveModal, setShowApproveModal] = useState<boolean>(false);
  const [showRevisionModal, setShowRevisionModal] = useState<boolean>(false);
  const [showRejectModal, setShowRejectModal] = useState<boolean>(false);
  const [submittingDecision, setSubmittingDecision] = useState<boolean>(false);

  // Revision Modal Inputs
  const [selectedRevisionItems, setSelectedRevisionItems] = useState<string[]>([]);
  const [revisionNoteInput, setRevisionNoteInput] = useState<string>("");

  // Reject Modal Inputs
  const [rejectReasonPreset, setRejectReasonPreset] = useState<string>("");
  const [rejectCustomNote, setRejectCustomNote] = useState<string>("");

  // Fetch hotels from Backend
  const fetchHotels = async (showToast = false) => {
    setLoading(true);
    try {
      const data = await adminApi.getHotels();
      if (Array.isArray(data) && data.length > 0) {
        const normalized = data.map((item, idx) => normalizeHotelFromApi(item, idx));
        setHotels(normalized);
      }
      if (showToast) {
        toast.success("Đã làm mới dữ liệu danh sách hồ sơ khách sạn!");
      }
    } catch (err) {
      console.error("[AdminHotelsPage] Error fetching hotels:", err);
      if (showToast) {
        toast.info("Đang hiển thị dữ liệu hồ sơ khách sạn hiện tại.");
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchHotels(false);
  }, []);

  // Selected Hotel Object
  const selectedHotel = useMemo(
    () => hotels.find((h) => String(h.id) === String(selectedHotelId)) || null,
    [hotels, selectedHotelId]
  );

  // Ensure checklist is initialized when opening a hotel
  const currentChecklist = useMemo(() => {
    if (!selectedHotel) return {};
    const key = String(selectedHotel.id);
    if (checklistsByHotel[key]) return checklistsByHotel[key];
    const defaultStatus: ChecklistItemStatus =
      selectedHotel.status === "APPROVED"
        ? "VALID"
        : selectedHotel.status === "REJECTED"
        ? "INVALID"
        : "UNCHECKED";
    const initial: Record<string, ChecklistItemStatus> = {};
    CHECKLIST_CRITERIA.forEach((c) => {
      initial[c.key] = defaultStatus;
    });
    return initial;
  }, [selectedHotel, checklistsByHotel]);

  const updateChecklistCriterion = (criterionKey: string, status: ChecklistItemStatus) => {
    if (!selectedHotel) return;
    const hotelKey = String(selectedHotel.id);
    setChecklistsByHotel((prev) => ({
      ...prev,
      [hotelKey]: {
        ...(prev[hotelKey] || currentChecklist),
        [criterionKey]: status,
      },
    }));
  };

  const markAllChecklistValid = () => {
    if (!selectedHotel) return;
    const hotelKey = String(selectedHotel.id);
    const allValid: Record<string, ChecklistItemStatus> = {};
    CHECKLIST_CRITERIA.forEach((c) => {
      allValid[c.key] = "VALID";
    });
    setChecklistsByHotel((prev) => ({
      ...prev,
      [hotelKey]: allValid,
    }));
    toast.success("Đã đánh dấu hoàn tất kiểm tra tất cả 7 tiêu chí!");
  };

  // Checklist Progress Calculation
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

  // Statistics counts for 5 KPI cards
  const stats = useMemo(() => {
    const total = hotels.length;
    const pending = hotels.filter((h) => h.status === "PENDING").length;
    const approved = hotels.filter((h) => h.status === "APPROVED").length;
    const needsRevision = hotels.filter((h) => h.status === "NEEDS_REVISION").length;
    const rejected = hotels.filter((h) => h.status === "REJECTED").length;
    return { total, pending, approved, needsRevision, rejected };
  }, [hotels]);

  // Available Cities for Filter
  const availableCities = useMemo(() => {
    const set = new Set<string>();
    hotels.forEach((h) => {
      if (h.city) set.add(h.city);
    });
    return Array.from(set);
  }, [hotels]);

  // Filtered & Sorted Hotels
  const filteredHotels = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    const list = hotels.filter((h) => {
      const matchSearch =
        !q ||
        h.name.toLowerCase().includes(q) ||
        h.code.toLowerCase().includes(q) ||
        h.partnerName.toLowerCase().includes(q) ||
        h.partnerEmail.toLowerCase().includes(q);
      const matchStatus = statusFilter === "ALL" || h.status === statusFilter;
      const matchCity =
        cityFilter === "ALL" || h.city.toLowerCase().includes(cityFilter.toLowerCase());
      const matchDate = !dateFilter || h.submittedAt.startsWith(dateFilter);
      return matchSearch && matchStatus && matchCity && matchDate;
    });

    return [...list].sort((a, b) => {
      if (sortBy === "newest") return b.submittedAt.localeCompare(a.submittedAt);
      if (sortBy === "oldest") return a.submittedAt.localeCompare(b.submittedAt);
      if (sortBy === "stars_desc") return b.starRating - a.starRating;
      if (sortBy === "name_asc") return a.name.localeCompare(b.name, "vi");
      return 0;
    });
  }, [hotels, searchQuery, statusFilter, cityFilter, dateFilter, sortBy]);

  // Pagination
  const totalPages = Math.max(1, Math.ceil(filteredHotels.length / pageSize));
  const paginatedHotels = useMemo(() => {
    const start = (currentPage - 1) * pageSize;
    return filteredHotels.slice(start, start + pageSize);
  }, [filteredHotels, currentPage, pageSize]);

  const handleClearFilters = () => {
    setSearchQuery("");
    setStatusFilter("ALL");
    setCityFilter("ALL");
    setDateFilter("");
    setSortBy("newest");
    setCurrentPage(1);
  };

  const handleOpenDetail = (hotel: HotelOnboardingRecord) => {
    setSelectedHotelId(hotel.id);
    setActiveTab("overview");
    setImageCategoryFilter("ALL");
    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  // Update individual Legal Document Status & Note locally
  const handleUpdateLegalDoc = (
    docId: string,
    updates: Partial<Pick<LegalDocItem, "status" | "adminNote">>
  ) => {
    if (!selectedHotel) return;
    setHotels((prev) =>
      prev.map((h) => {
        if (String(h.id) !== String(selectedHotel.id)) return h;
        return {
          ...h,
          legalDocs: h.legalDocs.map((d) => (d.id === docId ? { ...d, ...updates } : d)),
        };
      })
    );
  };

  // ── Decision Handlers (Approve / Needs Revision / Reject) ──────────────────

  const handleConfirmApprove = async () => {
    if (!selectedHotel) return;
    if (checklistStats.invalidCount > 0) {
      toast.error(
        `Không thể phê duyệt: Đang có ${checklistStats.invalidCount} tiêu chí bị đánh dấu "Không hợp lệ". Vui lòng kiểm tra lại hoặc chọn "Yêu cầu bổ sung"!`
      );
      return;
    }

    setSubmittingDecision(true);
    try {
      const nowStr = new Date().toISOString().slice(0, 16).replace("T", " ");
      const res = await adminApi.updateHotelStatus(
        selectedHotel.id,
        "APPROVED",
        "Hồ sơ đạt chuẩn niêm yết trên MeGo",
        "Đã kiểm duyệt đầy đủ thông tin, hình ảnh, chính sách và hồ sơ pháp lý."
      );

      setHotels((prev) =>
        prev.map((h) => {
          if (String(h.id) !== String(selectedHotel.id)) return h;
          const newHistoryItem: ReviewHistoryItem = {
            id: `HIST-${Date.now()}`,
            timestamp: nowStr,
            actorName: "Vũ Hoàng Nam (Admin)",
            actorRole: "ADMIN",
            action: "Phê duyệt hồ sơ khách sạn (APPROVED)",
            previousStatus: h.status,
            newStatus: "APPROVED",
            note: "Hồ sơ khách sạn đạt chuẩn thương mại và pháp lý, chính thức mở bán trên sàn MeGo.",
          };
          return {
            ...h,
            status: "APPROVED",
            reviewedAt: res?.reviewedAt || nowStr,
            reviewedBy: "Vũ Hoàng Nam (Admin)",
            history: [newHistoryItem, ...h.history],
          };
        })
      );

      markAllChecklistValid();
      setShowApproveModal(false);
      toast.success(`Đã phê duyệt khách sạn "${selectedHotel.name}" thành công!`);
    } catch (err) {
      toast.error("Có lỗi xảy ra khi phê duyệt hồ sơ khách sạn.");
    } finally {
      setSubmittingDecision(false);
    }
  };

  const handleConfirmNeedsRevision = async () => {
    if (!selectedHotel) return;
    if (!revisionNoteInput.trim() && selectedRevisionItems.length === 0) {
      toast.warning("Vui lòng chọn hạng mục hoặc nhập nội dung yêu cầu bổ sung hồ sơ!");
      return;
    }

    setSubmittingDecision(true);
    try {
      const nowStr = new Date().toISOString().slice(0, 16).replace("T", " ");
      const combinedNote = [
        selectedRevisionItems.length > 0
          ? `Hạng mục cần bổ sung: ${selectedRevisionItems.join(", ")}.`
          : "",
        revisionNoteInput.trim(),
      ]
        .filter(Boolean)
        .join(" ");

      await adminApi.updateHotelStatus(
        selectedHotel.id,
        "NEEDS_REVISION",
        "Yêu cầu bổ sung hồ sơ",
        combinedNote,
        selectedRevisionItems
      );

      setHotels((prev) =>
        prev.map((h) => {
          if (String(h.id) !== String(selectedHotel.id)) return h;
          const newHistoryItem: ReviewHistoryItem = {
            id: `HIST-${Date.now()}`,
            timestamp: nowStr,
            actorName: "Vũ Hoàng Nam (Admin)",
            actorRole: "ADMIN",
            action: "Yêu cầu đối tác bổ sung hồ sơ (NEEDS_REVISION)",
            previousStatus: h.status,
            newStatus: "NEEDS_REVISION",
            note: combinedNote,
          };
          return {
            ...h,
            status: "NEEDS_REVISION",
            reviewedAt: nowStr,
            reviewedBy: "Vũ Hoàng Nam (Admin)",
            revisionNote: combinedNote,
            history: [newHistoryItem, ...h.history],
          };
        })
      );

      setShowRevisionModal(false);
      setSelectedRevisionItems([]);
      setRevisionNoteInput("");
      toast.info(`Đã gửi yêu cầu bổ sung hồ sơ cho đối tác "${selectedHotel.partnerName}".`);
    } catch (err) {
      toast.error("Có lỗi xảy ra khi gửi yêu cầu bổ sung.");
    } finally {
      setSubmittingDecision(false);
    }
  };

  const handleConfirmReject = async () => {
    if (!selectedHotel) return;
    const finalReason = [rejectReasonPreset, rejectCustomNote.trim()].filter(Boolean).join(" — ");
    if (!finalReason) {
      toast.warning("Vui lòng nhập hoặc chọn lý do từ chối hồ sơ khách sạn!");
      return;
    }

    setSubmittingDecision(true);
    try {
      const nowStr = new Date().toISOString().slice(0, 16).replace("T", " ");
      await adminApi.updateHotelStatus(selectedHotel.id, "REJECTED", finalReason, finalReason);

      setHotels((prev) =>
        prev.map((h) => {
          if (String(h.id) !== String(selectedHotel.id)) return h;
          const newHistoryItem: ReviewHistoryItem = {
            id: `HIST-${Date.now()}`,
            timestamp: nowStr,
            actorName: "Vũ Hoàng Nam (Admin)",
            actorRole: "ADMIN",
            action: "Từ chối hồ sơ đăng ký khách sạn (REJECTED)",
            previousStatus: h.status,
            newStatus: "REJECTED",
            reason: finalReason,
          };
          return {
            ...h,
            status: "REJECTED",
            reviewedAt: nowStr,
            reviewedBy: "Vũ Hoàng Nam (Admin)",
            rejectionReason: finalReason,
            history: [newHistoryItem, ...h.history],
          };
        })
      );

      setShowRejectModal(false);
      setRejectReasonPreset("");
      setRejectCustomNote("");
      toast.error(`Đã từ chối hồ sơ khách sạn "${selectedHotel.name}".`);
    } catch (err) {
      toast.error("Có lỗi xảy ra khi từ chối hồ sơ khách sạn.");
    } finally {
      setSubmittingDecision(false);
    }
  };

  // Filtered images for Tab 3
  const filteredImages = useMemo(() => {
    if (!selectedHotel) return [];
    if (imageCategoryFilter === "ALL") return selectedHotel.images;
    return selectedHotel.images.filter((img) => img.category === imageCategoryFilter);
  }, [selectedHotel, imageCategoryFilter]);

  // Grouped amenities for Tab 4
  const groupedAmenities = useMemo(() => {
    if (!selectedHotel) return {};
    const groups: Record<string, HotelAmenityItem[]> = {};
    selectedHotel.amenities.forEach((am) => {
      const cat = am.category || "Tiện nghi chung";
      if (!groups[cat]) groups[cat] = [];
      groups[cat].push(am);
    });
    return groups;
  }, [selectedHotel]);

  // ══════════════════════════════════════════════════════════════════════════
  // RENDER 1: DETAIL VIEW (TRANG CHI TIẾT HỒ SƠ KHÁCH SẠN)
  // ══════════════════════════════════════════════════════════════════════════
  if (selectedHotel) {
    const statusBadge = getStatusBadge(selectedHotel.status);

    return (
      <div className="space-y-6 pb-24">
        {/* Top Navigation & Breadcrumb */}
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <button
            type="button"
            onClick={() => setSelectedHotelId(null)}
            className="inline-flex items-center gap-2 text-xs font-bold text-slate-600 hover:text-blue-600 bg-white px-3.5 py-2 rounded-xl border border-slate-200 shadow-2xs transition-colors w-fit"
          >
            <span>←</span>
            <span>Quay lại danh sách khách sạn</span>
          </button>

          <div className="text-[11px] font-semibold text-slate-400">
            Quản lý Khách sạn &gt; Hồ sơ xét duyệt &gt;{" "}
            <span className="text-slate-700 font-bold">{selectedHotel.code}</span>
          </div>
        </div>

        {/* Hotel Summary Header Card */}
        <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5">
          <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-5">
            <div className="flex flex-col sm:flex-row items-start sm:items-center gap-4">
              <div className="w-24 h-20 rounded-xl overflow-hidden bg-slate-100 border border-slate-200 shrink-0">
                <img
                  src={selectedHotel.thumbnailUrl}
                  alt={selectedHotel.name}
                  className="w-full h-full object-cover"
                />
              </div>

              <div className="space-y-1.5">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="px-2 py-0.5 rounded-md bg-blue-50 text-blue-700 border border-blue-200 font-mono text-[11px] font-bold">
                    {selectedHotel.code}
                  </span>
                  <span className="text-xs font-semibold text-slate-500">
                    {selectedHotel.propertyType}
                  </span>
                  <span className="text-amber-500 text-xs font-bold">
                    {"★".repeat(selectedHotel.starRating)} ({selectedHotel.starRating} Sao đề xuất)
                  </span>
                  <span
                    className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-bold border ${statusBadge.bg}`}
                  >
                    <span className={`w-1.5 h-1.5 rounded-full ${statusBadge.dot}`} />
                    {statusBadge.label} ({statusBadge.code})
                  </span>
                </div>

                <h1 className="text-lg sm:text-xl font-black text-slate-900 tracking-tight">
                  {selectedHotel.name}
                </h1>

                <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-slate-500">
                  <span>
                    📍 <strong className="text-slate-700">{selectedHotel.city}</strong> —{" "}
                    {selectedHotel.address}
                  </span>
                  <span>
                    🏢 Đối tác:{" "}
                    <strong className="text-slate-700">{selectedHotel.partnerName}</strong> (
                    {selectedHotel.partnerRepName})
                  </span>
                  <span>
                    🕒 Ngày gửi hồ sơ:{" "}
                    <strong className="text-slate-700">{selectedHotel.submittedAt}</strong>
                  </span>
                </div>
              </div>
            </div>

            {/* Quick Progress Pill */}
            <div className="bg-slate-50 border border-slate-200/80 rounded-xl p-3.5 min-w-[230px]">
              <div className="flex items-center justify-between text-xs mb-1.5">
                <span className="font-bold text-slate-700">Tiến độ kiểm tra hồ sơ</span>
                <span className="font-black text-blue-600">
                  {checklistStats.validCount}/{checklistStats.total} ({checklistStats.percent}%)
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
                  Hợp lệ: <strong className="text-emerald-600">{checklistStats.validCount}</strong>
                </span>
                <span>
                  Lỗi: <strong className="text-rose-600">{checklistStats.invalidCount}</strong>
                </span>
                <button
                  type="button"
                  onClick={markAllChecklistValid}
                  className="text-blue-600 hover:underline font-bold"
                >
                  ✓ Đánh dấu tất cả
                </button>
              </div>
            </div>
          </div>

          {/* Alert Banners for Revision or Rejection */}
          {selectedHotel.status === "NEEDS_REVISION" && selectedHotel.revisionNote && (
            <div className="mt-4 p-3.5 rounded-xl bg-blue-50/80 border border-blue-200 text-xs text-blue-900 flex items-start gap-2.5">
              <span className="text-base leading-none">ℹ️</span>
              <div>
                <div className="font-bold">Yêu cầu bổ sung hồ sơ đã gửi cho Partner:</div>
                <p className="mt-0.5 text-blue-800">{selectedHotel.revisionNote}</p>
              </div>
            </div>
          )}

          {selectedHotel.status === "REJECTED" && selectedHotel.rejectionReason && (
            <div className="mt-4 p-3.5 rounded-xl bg-rose-50/80 border border-rose-200 text-xs text-rose-900 flex items-start gap-2.5">
              <span className="text-base leading-none">⚠️</span>
              <div>
                <div className="font-bold">Hồ sơ khách sạn đã bị từ chối:</div>
                <p className="mt-0.5 text-rose-800">{selectedHotel.rejectionReason}</p>
              </div>
            </div>
          )}
        </div>

        {/* 7 Tabs Navigation Bar */}
        <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-1.5 flex items-center gap-1 overflow-x-auto">
          {[
            { key: "overview", label: "1. Tổng quan", badge: null },
            { key: "info", label: "2. Thông tin khách sạn", badge: null },
            { key: "images", label: "3. Hình ảnh", badge: selectedHotel.images.length },
            { key: "amenities", label: "4. Tiện nghi & dịch vụ", badge: selectedHotel.amenities.length },
            { key: "policy", label: "5. Chính sách", badge: null },
            { key: "legal", label: "6. Hồ sơ pháp lý", badge: selectedHotel.legalDocs.length },
            { key: "history", label: "7. Lịch sử xét duyệt", badge: selectedHotel.history.length },
          ].map((tab) => {
            const isActive = activeTab === tab.key;
            const tabCriteria = CHECKLIST_CRITERIA.filter((c) => c.tabTarget === tab.key);
            const allTabValid =
              tabCriteria.length > 0 &&
              tabCriteria.every((c) => currentChecklist[c.key] === "VALID");
            const anyTabInvalid =
              tabCriteria.length > 0 &&
              tabCriteria.some((c) => currentChecklist[c.key] === "INVALID");

            return (
              <button
                key={tab.key}
                type="button"
                onClick={() => setActiveTab(tab.key as DetailTabKey)}
                className={`px-3.5 py-2 rounded-xl text-xs font-bold whitespace-nowrap transition-all flex items-center gap-1.5 ${
                  isActive
                    ? "bg-blue-600 text-white shadow-xs"
                    : "text-slate-600 hover:bg-slate-100 hover:text-slate-900"
                }`}
              >
                <span>{tab.label}</span>
                {allTabValid && (
                  <span
                    className={`w-4 h-4 rounded-full text-[10px] flex items-center justify-center font-black ${
                      isActive ? "bg-white text-emerald-600" : "bg-emerald-100 text-emerald-700"
                    }`}
                    title="Đã kiểm tra hợp lệ"
                  >
                    ✓
                  </span>
                )}
                {anyTabInvalid && (
                  <span
                    className={`w-4 h-4 rounded-full text-[10px] flex items-center justify-center font-black ${
                      isActive ? "bg-white text-rose-600" : "bg-rose-100 text-rose-700"
                    }`}
                    title="Có mục không hợp lệ"
                  >
                    !
                  </span>
                )}
                {tab.badge !== null && (
                  <span
                    className={`px-1.5 py-0.2 rounded-full text-[10px] ${
                      isActive ? "bg-white/20 text-white" : "bg-slate-100 text-slate-600"
                    }`}
                  >
                    {tab.badge}
                  </span>
                )}
              </button>
            );
          })}
        </div>

        {/* Inline Checklist Bar for Tabs 2 -> 6 (Tick directly without going back to Tab 1) */}
        {(() => {
          const tabCriteria = CHECKLIST_CRITERIA.filter((c) => c.tabTarget === activeTab);
          if (tabCriteria.length === 0) return null;

          const tabOrder: DetailTabKey[] = [
            "overview",
            "info",
            "images",
            "amenities",
            "policy",
            "legal",
            "history",
          ];
          const nextTab = tabOrder[tabOrder.indexOf(activeTab) + 1] || "overview";
          const allCheckedInTab = tabCriteria.every((c) => currentChecklist[c.key] === "VALID");

          const markCurrentTabAndNext = () => {
            if (!selectedHotel) return;
            const hotelKey = String(selectedHotel.id);
            const updated = { ...(checklistsByHotel[hotelKey] || currentChecklist) };
            tabCriteria.forEach((c) => {
              updated[c.key] = "VALID";
            });
            setChecklistsByHotel((prev) => ({
              ...prev,
              [hotelKey]: updated,
            }));
            setActiveTab(nextTab);
            toast.success("Đã đánh dấu kiểm tra hợp lệ và chuyển sang tab tiếp theo!");
          };

          return (
            <div className="bg-blue-50/70 border border-blue-200/80 rounded-2xl p-3.5 flex flex-col lg:flex-row lg:items-center justify-between gap-3">
              <div className="flex flex-wrap items-center gap-2">
                <span className="text-xs font-black text-blue-900 mr-1">
                  📋 Checklist tại Tab này:
                </span>
                {tabCriteria.map((criterion) => {
                  const st = currentChecklist[criterion.key] || "UNCHECKED";
                  return (
                    <div
                      key={criterion.key}
                      className="inline-flex items-center gap-1.5 bg-white px-2.5 py-1.5 rounded-xl border border-slate-200 shadow-2xs text-xs"
                    >
                      <span className="font-bold text-slate-800">{criterion.label}:</span>
                      <button
                        type="button"
                        onClick={() => updateChecklistCriterion(criterion.key, "VALID")}
                        className={`px-2 py-0.5 rounded-md text-[11px] font-bold transition-colors ${
                          st === "VALID"
                            ? "bg-emerald-600 text-white"
                            : "bg-slate-100 text-slate-600 hover:bg-emerald-50 hover:text-emerald-700"
                        }`}
                      >
                        ✓ Đã kiểm tra
                      </button>
                      <button
                        type="button"
                        onClick={() => updateChecklistCriterion(criterion.key, "INVALID")}
                        className={`px-2 py-0.5 rounded-md text-[11px] font-bold transition-colors ${
                          st === "INVALID"
                            ? "bg-rose-600 text-white"
                            : "bg-slate-100 text-slate-600 hover:bg-rose-50 hover:text-rose-700"
                        }`}
                      >
                        ✕ Lỗi
                      </button>
                    </div>
                  );
                })}
              </div>

              <div className="flex items-center gap-2 shrink-0">
                <button
                  type="button"
                  onClick={markCurrentTabAndNext}
                  className={`px-3.5 py-1.5 rounded-xl text-xs font-bold shadow-2xs transition-colors ${
                    allCheckedInTab
                      ? "bg-emerald-600 hover:bg-emerald-700 text-white"
                      : "bg-blue-600 hover:bg-blue-700 text-white"
                  }`}
                >
                  ✓ Xác nhận Tab này hợp lệ &amp; Sang Tab tiếp →
                </button>
              </div>
            </div>
          );
        })()}

        {/* ── TAB 1: TỔNG QUAN ─────────────────────────────────────────────── */}
        {activeTab === "overview" && (
          <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
            {/* Left 2 Columns: Key Information Summary & Room Types */}
            <div className="lg:col-span-2 space-y-6">
              {/* Key Info Cards */}
              <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5">
                <div className="flex items-center justify-between pb-3 mb-4 border-b border-slate-100">
                  <h2 className="text-sm font-black text-slate-900">
                    Thông tin tóm tắt cơ sở lưu trú
                  </h2>
                  <button
                    type="button"
                    onClick={() => setActiveTab("info")}
                    className="text-xs font-bold text-blue-600 hover:underline"
                  >
                    Xem chi tiết →
                  </button>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
                  <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold mb-1">Tên khách sạn</div>
                    <div className="font-bold text-slate-900 text-sm">{selectedHotel.name}</div>
                  </div>
                  <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold mb-1">
                      Loại hình &amp; Hạng sao đề xuất
                    </div>
                    <div className="font-bold text-slate-900 text-sm flex items-center gap-2">
                      <span>{selectedHotel.propertyType}</span>
                      <span className="text-amber-500">{"★".repeat(selectedHotel.starRating)}</span>
                    </div>
                  </div>
                  <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold mb-1">Số điện thoại lễ tân</div>
                    <div className="font-bold text-slate-900 font-mono">{selectedHotel.phone}</div>
                  </div>
                  <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold mb-1">Email liên hệ</div>
                    <div className="font-bold text-slate-900">{selectedHotel.email}</div>
                  </div>
                  <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold mb-1">Partner sở hữu</div>
                    <div className="font-bold text-slate-900">{selectedHotel.partnerName}</div>
                    <div className="text-[11px] text-slate-500 mt-0.5">
                      Đại diện: {selectedHotel.partnerRepName} ({selectedHotel.partnerCode})
                    </div>
                  </div>
                  <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold mb-1">Trạng thái hồ sơ</div>
                    <div className="flex items-center gap-2 mt-0.5">
                      <span
                        className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-bold border ${statusBadge.bg}`}
                      >
                        <span className={`w-1.5 h-1.5 rounded-full ${statusBadge.dot}`} />
                        {statusBadge.label}
                      </span>
                    </div>
                  </div>
                  <div className="sm:col-span-2 p-3.5 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold mb-1">Địa chỉ đăng ký</div>
                    <div className="font-bold text-slate-900">
                      {selectedHotel.address}
                    </div>
                  </div>
                </div>
              </div>

              {/* Room Types Summary Table */}
              <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5">
                <div className="flex items-center justify-between pb-3 mb-4 border-b border-slate-100">
                  <div>
                    <h2 className="text-sm font-black text-slate-900">
                      Cơ cấu Hạng phòng &amp; Quỹ phòng ({selectedHotel.roomTypes.length} hạng phòng •{" "}
                      {selectedHotel.totalKeys} phòng)
                    </h2>
                    <p className="text-[11px] text-slate-500 mt-0.5">
                      Dữ liệu hạng phòng do Partner cấu hình trong phân hệ Quản lý Phòng.
                    </p>
                  </div>
                  <span className="px-2.5 py-1 rounded-lg bg-blue-50 text-blue-700 font-bold text-xs">
                    Giá từ {formatCurrencyVND(selectedHotel.minPrice)}/đêm
                  </span>
                </div>

                <div className="overflow-x-auto">
                  <table className="w-full text-left text-xs">
                    <thead className="bg-slate-50 text-slate-500 font-bold uppercase text-[10px]">
                      <tr>
                        <th className="py-2.5 px-3">Mã</th>
                        <th className="py-2.5 px-3">Tên hạng phòng</th>
                        <th className="py-2.5 px-3">Loại giường</th>
                        <th className="py-2.5 px-3">Diện tích</th>
                        <th className="py-2.5 px-3">Sức chứa</th>
                        <th className="py-2.5 px-3">Số phòng</th>
                        <th className="py-2.5 px-3 text-right">Giá niêm yết</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {selectedHotel.roomTypes.map((rt) => (
                        <tr key={rt.id} className="hover:bg-slate-50/60">
                          <td className="py-2.5 px-3 font-mono font-bold text-blue-600">{rt.id}</td>
                          <td className="py-2.5 px-3 font-bold text-slate-900">{rt.name}</td>
                          <td className="py-2.5 px-3 text-slate-600">{rt.bedType}</td>
                          <td className="py-2.5 px-3 text-slate-600">{rt.sizeSqm} m²</td>
                          <td className="py-2.5 px-3 text-slate-600">{rt.maxGuests} người lớn</td>
                          <td className="py-2.5 px-3 font-bold text-slate-800">
                            {rt.totalRooms} phòng
                          </td>
                          <td className="py-2.5 px-3 text-right font-bold text-emerald-700">
                            {formatCurrencyVND(rt.basePrice)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            </div>

            {/* Right Column: Section 6 — Checklist kiểm tra của Admin */}
            <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-4 h-fit">
              <div className="flex items-center justify-between border-b border-slate-100 pb-3">
                <div>
                  <h2 className="text-sm font-black text-slate-900">Checklist kiểm tra hồ sơ</h2>
                  <p className="text-[11px] text-slate-500 mt-0.5">
                    Đánh giá 7 hạng mục trước khi ra quyết định phê duyệt.
                  </p>
                </div>
                <span className="px-2.5 py-1 rounded-full bg-blue-50 text-blue-700 font-black text-xs">
                  {checklistStats.percent}%
                </span>
              </div>

              <div className="space-y-2.5">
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
                      <div className="flex items-start justify-between gap-2">
                        <div>
                          <div className="text-xs font-bold text-slate-900 flex items-center gap-1.5">
                            <span>{criterion.label}</span>
                            {criterion.required && (
                              <span className="text-rose-500 text-[10px]" title="Tiêu chí bắt buộc">
                                *
                              </span>
                            )}
                          </div>
                          <p className="text-[11px] text-slate-500 mt-0.5">
                            {criterion.description}
                          </p>
                        </div>
                        <button
                          type="button"
                          onClick={() => setActiveTab(criterion.tabTarget)}
                          className="text-[10px] font-bold text-blue-600 hover:underline shrink-0"
                        >
                          Kiểm tra →
                        </button>
                      </div>

                      <div className="flex items-center gap-1.5 mt-2.5 pt-2 border-t border-slate-200/50">
                        <button
                          type="button"
                          onClick={() => updateChecklistCriterion(criterion.key, "UNCHECKED")}
                          className={`px-2 py-1 rounded-lg text-[10px] font-bold transition-colors ${
                            st === "UNCHECKED"
                              ? "bg-slate-700 text-white"
                              : "bg-white text-slate-600 border border-slate-200 hover:bg-slate-100"
                          }`}
                        >
                          Chưa kiểm tra
                        </button>
                        <button
                          type="button"
                          onClick={() => updateChecklistCriterion(criterion.key, "VALID")}
                          className={`px-2 py-1 rounded-lg text-[10px] font-bold transition-colors ${
                            st === "VALID"
                              ? "bg-emerald-600 text-white"
                              : "bg-white text-emerald-700 border border-emerald-200 hover:bg-emerald-50"
                          }`}
                        >
                          ✓ Đã kiểm tra
                        </button>
                        <button
                          type="button"
                          onClick={() => updateChecklistCriterion(criterion.key, "INVALID")}
                          className={`px-2 py-1 rounded-lg text-[10px] font-bold transition-colors ${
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
            </div>
          </div>
        )}

        {/* ── TAB 2: THÔNG TIN KHÁCH SẠN ───────────────────────────────────── */}
        {activeTab === "info" && (
          <div className="space-y-6">
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
              {/* Group 1: Thông tin cơ bản */}
              <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-4">
                <div className="border-b border-slate-100 pb-3 flex items-center justify-between">
                  <h2 className="text-sm font-black text-slate-900">1. Thông tin cơ bản</h2>
                  <span className="text-[11px] font-bold text-blue-600 bg-blue-50 px-2.5 py-0.5 rounded-md">
                    Hotel Profile
                  </span>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
                  <div>
                    <div className="text-slate-400 font-semibold">Tên khách sạn</div>
                    <div className="font-bold text-slate-900 mt-0.5">{selectedHotel.name}</div>
                  </div>
                  <div>
                    <div className="text-slate-400 font-semibold">Loại hình lưu trú</div>
                    <div className="font-bold text-slate-900 mt-0.5">
                      {selectedHotel.propertyType}
                    </div>
                  </div>
                  <div>
                    <div className="text-slate-400 font-semibold">Số điện thoại lễ tân</div>
                    <div className="font-bold text-slate-900 font-mono mt-0.5">
                      {selectedHotel.phone}
                    </div>
                  </div>
                  <div>
                    <div className="text-slate-400 font-semibold">Email lễ tân</div>
                    <div className="font-bold text-slate-900 mt-0.5">{selectedHotel.email}</div>
                  </div>
                  <div>
                    <div className="text-slate-400 font-semibold">Mã số thuế doanh nghiệp</div>
                    <div className="font-bold text-blue-700 font-mono mt-0.5">
                      {selectedHotel.taxCode}
                    </div>
                  </div>
                  <div>
                    <div className="text-slate-400 font-semibold">Hạng sao đề xuất</div>
                    <div className="font-bold text-amber-500 mt-0.5">
                      {"★".repeat(selectedHotel.starRating)} ({selectedHotel.starRating} Sao)
                    </div>
                  </div>
                  <div className="sm:col-span-2">
                    <div className="text-slate-400 font-semibold mb-1">Mô tả chi tiết</div>
                    <p className="text-slate-700 leading-relaxed bg-slate-50 p-3.5 rounded-xl border border-slate-100">
                      {selectedHotel.description}
                    </p>
                  </div>
                </div>
              </div>

              {/* Group 2: Thông tin Partner */}
              <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-4">
                <div className="border-b border-slate-100 pb-3 flex items-center justify-between">
                  <h2 className="text-sm font-black text-slate-900">
                    2. Thông tin Partner sở hữu
                  </h2>
                  <span className="text-[11px] font-bold text-emerald-700 bg-emerald-50 px-2.5 py-0.5 rounded-md">
                    Mã Partner: {selectedHotel.partnerCode}
                  </span>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 text-xs">
                  <div className="sm:col-span-2">
                    <div className="text-slate-400 font-semibold">Tên đơn vị kinh doanh</div>
                    <div className="font-bold text-slate-900 text-sm mt-0.5">
                      {selectedHotel.partnerName}
                    </div>
                  </div>
                  <div>
                    <div className="text-slate-400 font-semibold">Tên người đại diện pháp luật</div>
                    <div className="font-bold text-slate-900 mt-0.5">
                      {selectedHotel.partnerRepName}
                    </div>
                  </div>
                  <div>
                    <div className="text-slate-400 font-semibold">Mã định danh Partner</div>
                    <div className="font-bold font-mono text-blue-700 mt-0.5">
                      {selectedHotel.partnerCode}
                    </div>
                  </div>
                  <div>
                    <div className="text-slate-400 font-semibold">Email tài khoản Partner</div>
                    <div className="font-bold text-slate-900 mt-0.5">
                      {selectedHotel.partnerEmail}
                    </div>
                  </div>
                  <div>
                    <div className="text-slate-400 font-semibold">Số điện thoại liên hệ</div>
                    <div className="font-bold font-mono text-slate-900 mt-0.5">
                      {selectedHotel.partnerPhone}
                    </div>
                  </div>
                  <div className="sm:col-span-2">
                    <div className="text-slate-400 font-semibold mb-1">Trạng thái Partner</div>
                    <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-[11px] font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">
                      <span className="w-1.5 h-1.5 rounded-full bg-emerald-500" />
                      Đã xác thực pháp nhân ({selectedHotel.partnerStatus})
                    </span>
                  </div>
                </div>
              </div>
            </div>

            {/* Group 3: Địa chỉ và vị trí */}
            <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-4">
              <div className="border-b border-slate-100 pb-3 flex items-center justify-between">
                <h2 className="text-sm font-black text-slate-900">3. Địa chỉ và vị trí định vị</h2>
                <a
                  href={`https://www.google.com/maps?q=${selectedHotel.latitude},${selectedHotel.longitude}`}
                  target="_blank"
                  rel="noreferrer"
                  className="text-xs font-bold text-blue-600 hover:underline"
                >
                  Mở trên Google Maps ↗
                </a>
              </div>

              <div className="grid grid-cols-1 lg:grid-cols-3 gap-5 items-center">
                <div className="space-y-3 text-xs">
                  <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold">Tỉnh / Thành phố</div>
                    <div className="font-bold text-slate-900 mt-0.5">{selectedHotel.city}</div>
                  </div>
                  <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold">Quận / Huyện / Phường / Xã</div>
                    <div className="font-bold text-slate-900 mt-0.5">{selectedHotel.district}</div>
                  </div>
                  <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold">Địa chỉ cụ thể</div>
                    <div className="font-bold text-slate-900 mt-0.5">{selectedHotel.address}</div>
                  </div>
                  <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                    <div className="text-slate-400 font-semibold">Tọa độ GPS (Lat, Lng)</div>
                    <div className="font-mono font-bold text-blue-700 mt-0.5">
                      {selectedHotel.latitude.toFixed(4)}, {selectedHotel.longitude.toFixed(4)}
                    </div>
                  </div>
                </div>

                <div className="lg:col-span-2 h-64 rounded-xl overflow-hidden border border-slate-200 bg-slate-100 relative">
                  <iframe
                    title={`Bản đồ vị trí ${selectedHotel.name}`}
                    width="100%"
                    height="100%"
                    style={{ border: 0 }}
                    loading="lazy"
                    src={`https://www.openstreetmap.org/export/embed.html?bbox=${
                      selectedHotel.longitude - 0.015
                    }%2C${selectedHotel.latitude - 0.01}%2C${
                      selectedHotel.longitude + 0.015
                    }%2C${selectedHotel.latitude + 0.01}&layer=mapnik&marker=${
                      selectedHotel.latitude
                    }%2C${selectedHotel.longitude}`}
                  />
                </div>
              </div>
            </div>
          </div>
        )}

        {/* ── TAB 3: HÌNH ẢNH KHÁCH SẠN ────────────────────────────────────── */}
        {activeTab === "images" && (
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-5">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-slate-100 pb-4">
              <div>
                <h2 className="text-sm font-black text-slate-900">
                  Thư viện Hình ảnh Khách sạn ({selectedHotel.images.length} ảnh)
                </h2>
                <p className="text-xs text-slate-500 mt-0.5">
                  Nhấn vào từng ảnh để mở chế độ xem lớn (Lightbox) và kiểm tra chất lượng hình ảnh.
                </p>
              </div>

              {/* Category Filter Pills */}
              <div className="flex flex-wrap items-center gap-1.5">
                {[
                  "ALL",
                  "Ảnh đại diện",
                  "Ảnh bên ngoài khách sạn",
                  "Ảnh sảnh lễ tân",
                  "Ảnh phòng nghỉ",
                  "Ảnh nhà hàng",
                  "Ảnh hồ bơi và tiện ích",
                ].map((cat) => (
                  <button
                    key={cat}
                    type="button"
                    onClick={() => setImageCategoryFilter(cat)}
                    className={`px-2.5 py-1 rounded-lg text-[11px] font-bold transition-colors ${
                      imageCategoryFilter === cat
                        ? "bg-blue-600 text-white"
                        : "bg-slate-100 text-slate-600 hover:bg-slate-200"
                    }`}
                  >
                    {cat === "ALL" ? "Tất cả ảnh" : cat}
                  </button>
                ))}
              </div>
            </div>

            {/* Grid Gallery */}
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
              {filteredImages.map((img, idx) => (
                <div
                  key={img.id}
                  onClick={() => setLightboxIndex(idx)}
                  className="group cursor-pointer rounded-xl border border-slate-200/80 overflow-hidden bg-slate-50 hover:shadow-md transition-all flex flex-col"
                >
                  <div className="aspect-16/10 w-full overflow-hidden bg-slate-100 relative">
                    <img
                      src={img.url}
                      alt={img.caption}
                      className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-300"
                    />
                    <span className="absolute top-2.5 left-2.5 px-2.5 py-0.5 rounded-md bg-slate-900/75 text-white text-[10px] font-bold backdrop-blur-xs">
                      {img.category}
                    </span>
                    {img.isPrimary && (
                      <span className="absolute top-2.5 right-2.5 px-2 py-0.5 rounded-md bg-blue-600 text-white text-[10px] font-bold">
                        Ảnh chính
                      </span>
                    )}
                  </div>
                  <div className="p-3 flex items-center justify-between gap-2 text-xs">
                    <span className="font-bold text-slate-800 line-clamp-1">{img.caption}</span>
                    <span className="text-blue-600 font-bold shrink-0">Phóng to ⤢</span>
                  </div>
                </div>
              ))}
            </div>
          </div>
        )}

        {/* ── TAB 4: TIỆN NGHI & DỊCH VỤ ───────────────────────────────────── */}
        {activeTab === "amenities" && (
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-5">
            <div className="border-b border-slate-100 pb-3">
              <h2 className="text-sm font-black text-slate-900">
                Tiện nghi &amp; Dịch vụ được Partner khai báo ({selectedHotel.amenities.length} tiện ích)
              </h2>
              <p className="text-xs text-slate-500 mt-0.5">
                Phân nhóm theo tiêu chuẩn cơ sở vật chất của hệ thống MeGo.
              </p>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
              {Object.entries(groupedAmenities).map(([categoryName, items]) => (
                <div
                  key={categoryName}
                  className="p-4 rounded-xl bg-slate-50/70 border border-slate-200/80 space-y-3"
                >
                  <div className="flex items-center justify-between">
                    <h3 className="text-xs font-black text-slate-800 uppercase tracking-wider">
                      {categoryName}
                    </h3>
                    <span className="text-[11px] font-bold text-blue-600 bg-blue-50 px-2 py-0.5 rounded-md">
                      {items.length} tiện nghi
                    </span>
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                    {items.map((am) => (
                      <div
                        key={am.id}
                        className="flex items-center gap-2.5 p-2.5 rounded-lg bg-white border border-slate-200/70 text-xs font-semibold text-slate-800"
                      >
                        <span className="text-base">{am.icon || "✨"}</span>
                        <span>{am.name}</span>
                      </div>
                    ))}
                  </div>
                </div>
              ))}
            </div>
          </div>
        )}

        {/* ── TAB 5: CHÍNH SÁCH KHÁCH SẠN ──────────────────────────────────── */}
        {activeTab === "policy" && (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
            {/* Check-in / Check-out */}
            <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-4">
              <h2 className="text-sm font-black text-slate-900 border-b border-slate-100 pb-3">
                1. Thời gian Nhận phòng &amp; Trả phòng
              </h2>
              <div className="grid grid-cols-3 gap-3 text-xs">
                <div className="p-3.5 rounded-xl bg-blue-50/60 border border-blue-100">
                  <div className="text-slate-500 font-semibold">Nhận phòng từ</div>
                  <div className="text-base font-black text-blue-700 mt-1">
                    {selectedHotel.policy.checkInFrom}
                  </div>
                </div>
                <div className="p-3.5 rounded-xl bg-blue-50/60 border border-blue-100">
                  <div className="text-slate-500 font-semibold">Nhận phòng đến</div>
                  <div className="text-base font-black text-blue-700 mt-1">
                    {selectedHotel.policy.checkInUntil}
                  </div>
                </div>
                <div className="p-3.5 rounded-xl bg-amber-50/60 border border-amber-100">
                  <div className="text-slate-500 font-semibold">Trả phòng trước</div>
                  <div className="text-base font-black text-amber-700 mt-1">
                    {selectedHotel.policy.checkOutUntil}
                  </div>
                </div>
              </div>
            </div>

            {/* Cancellation & Payment */}
            <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-4">
              <h2 className="text-sm font-black text-slate-900 border-b border-slate-100 pb-3">
                2. Chính sách Hủy phòng &amp; Thanh toán
              </h2>
              <div className="grid grid-cols-2 gap-3 text-xs">
                <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                  <div className="text-slate-400 font-semibold">Hủy miễn phí trước</div>
                  <div className="font-bold text-slate-900 mt-0.5">
                    {selectedHotel.policy.freeCancelBeforeHours} giờ trước Check-in
                  </div>
                </div>
                <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                  <div className="text-slate-400 font-semibold">Phí hủy sau thời hạn</div>
                  <div className="font-bold text-rose-600 mt-0.5">
                    {selectedHotel.policy.cancellationFeePercent}% tổng giá trị đơn
                  </div>
                </div>
                <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                  <div className="text-slate-400 font-semibold">Cho phép hoàn tiền</div>
                  <div className="font-bold text-emerald-700 mt-0.5">
                    {selectedHotel.policy.refundable ? "Có hỗ trợ hoàn tiền" : "Không hoàn tiền"}
                  </div>
                </div>
                <div className="p-3 rounded-xl bg-slate-50 border border-slate-100">
                  <div className="text-slate-400 font-semibold">Thanh toán tại khách sạn</div>
                  <div className="font-bold text-slate-900 mt-0.5">
                    {selectedHotel.policy.allowPayAtHotel ? "Cho phép trả tại quầy" : "Chỉ thu trước Online"}
                  </div>
                </div>
              </div>
            </div>

            {/* Detailed House Rules */}
            <div className="md:col-span-2 bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-4">
              <h2 className="text-sm font-black text-slate-900 border-b border-slate-100 pb-3">
                3. Quy định Lưu trú Chi tiết
              </h2>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4 text-xs">
                <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 space-y-1">
                  <div className="font-bold text-slate-900">🔞 Quy định độ tuổi</div>
                  <p className="text-slate-600">{selectedHotel.policy.ageRestriction}</p>
                </div>
                <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 space-y-1">
                  <div className="font-bold text-slate-900">👶 Chính sách trẻ em &amp; Giường phụ</div>
                  <p className="text-slate-600">{selectedHotel.policy.childPolicy}</p>
                </div>
                <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 space-y-1">
                  <div className="font-bold text-slate-900">🐾 Quy định vật nuôi</div>
                  <p className="text-slate-600">{selectedHotel.policy.petPolicy}</p>
                </div>
                <div className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 space-y-1">
                  <div className="font-bold text-slate-900">🚭 Chính sách hút thuốc</div>
                  <p className="text-slate-600">{selectedHotel.policy.smokingPolicy}</p>
                </div>
                <div className="md:col-span-2 p-3.5 rounded-xl bg-slate-50 border border-slate-100 space-y-1">
                  <div className="font-bold text-slate-900">📌 Các quy định khác của khách sạn</div>
                  <p className="text-slate-600">{selectedHotel.policy.otherRules}</p>
                </div>
              </div>
            </div>
          </div>
        )}

        {/* ── TAB 6: HỒ SƠ PHÁP LÝ ─────────────────────────────────────────── */}
        {activeTab === "legal" && (
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-5">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-slate-100 pb-4">
              <div>
                <h2 className="text-sm font-black text-slate-900">
                  Danh mục Hồ sơ Pháp lý &amp; Giấy phép Kinh doanh Lưu trú
                </h2>
                <p className="text-xs text-slate-500 mt-0.5">
                  Admin kiểm tra từng tài liệu, đánh dấu trạng thái hợp lệ/cần bổ sung và ghi chú lý do. Giấy chứng nhận xếp hạng sao không bắt buộc đối với cơ sở dưới 4 sao hoặc Homestay/Villa.
                </p>
              </div>
            </div>

            <div className="space-y-4">
              {selectedHotel.legalDocs.map((doc) => {
                const badge = getDocStatusBadge(doc.status);
                return (
                  <div
                    key={doc.id}
                    className="p-4 rounded-xl border border-slate-200/80 bg-slate-50/50 space-y-3"
                  >
                    <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-3">
                      <div className="space-y-1">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="font-bold text-slate-900 text-sm">{doc.name}</span>
                          {doc.required ? (
                            <span className="px-2 py-0.5 rounded bg-slate-200/80 text-slate-700 text-[10px] font-bold">
                              Bắt buộc
                            </span>
                          ) : (
                            <span className="px-2 py-0.5 rounded bg-slate-100 text-slate-500 text-[10px] font-medium">
                              Không bắt buộc (Tùy loại hình)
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
                            📄 Tên file: <strong className="text-slate-700 font-mono">{doc.fileName}</strong>
                          </span>
                          <span>
                            Định dạng: <strong className="text-blue-600">{doc.fileFormat}</strong>
                          </span>
                          <span>Ngày tải lên: {doc.uploadedAt}</span>
                        </div>
                      </div>

                      {/* Document View / Download / Status Toggle */}
                      <div className="flex flex-wrap items-center gap-2">
                        <button
                          type="button"
                          onClick={() => setPreviewDoc(doc)}
                          className="px-3 py-1.5 rounded-lg bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold transition-colors"
                        >
                          👁️ Xem tài liệu
                        </button>
                        <a
                          href={doc.fileUrl}
                          download={doc.fileName}
                          target="_blank"
                          rel="noreferrer"
                          className="px-3 py-1.5 rounded-lg bg-white hover:bg-slate-100 text-slate-700 border border-slate-200 text-xs font-bold transition-colors"
                        >
                          ⬇ Tải xuống
                        </a>

                        <select
                          value={doc.status}
                          onChange={(e) =>
                            handleUpdateLegalDoc(doc.id, {
                              status: e.target.value as DocCheckStatus,
                            })
                          }
                          aria-label={`Trạng thái tài liệu ${doc.name}`}
                          className="px-2.5 py-1.5 rounded-lg bg-white border border-slate-200 text-xs font-bold text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
                        >
                          <option value="UNCHECKED">Chưa kiểm tra</option>
                          <option value="VALID">✓ Hợp lệ</option>
                          <option value="NEEDS_REVISION">⚠ Cần bổ sung</option>
                          <option value="INVALID">✕ Không hợp lệ</option>
                        </select>
                      </div>
                    </div>

                    {/* Admin Note per document */}
                    <div className="flex flex-col sm:flex-row items-start sm:items-center gap-2 pt-2 border-t border-slate-200/60 text-xs">
                      <span className="font-bold text-slate-600 shrink-0">Ghi chú của Admin:</span>
                      <input
                        type="text"
                        value={doc.adminNote}
                        onChange={(e) =>
                          handleUpdateLegalDoc(doc.id, { adminNote: e.target.value })
                        }
                        placeholder="Nhập nhận xét hoặc lý do nếu tài liệu không hợp lệ / cần bổ sung..."
                        className="w-full px-3 py-1.5 rounded-lg bg-white border border-slate-200 text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
                      />
                    </div>
                  </div>
                );
              })}
            </div>
          </div>
        )}

        {/* ── TAB 7: LỊCH SỬ XÉT DUYỆT (TIMELINE) ──────────────────────────── */}
        {activeTab === "history" && (
          <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs p-5 space-y-5">
            <div className="border-b border-slate-100 pb-3">
              <h2 className="text-sm font-black text-slate-900">
                Lịch sử Xét duyệt &amp; Cập nhật Hồ sơ (Audit Timeline)
              </h2>
              <p className="text-xs text-slate-500 mt-0.5">
                Ghi nhận đầy đủ thời gian gửi hồ sơ, người thực hiện và lý do thay đổi trạng thái.
              </p>
            </div>

            <div className="relative pl-6 border-l-2 border-slate-200 space-y-6 my-2">
              {selectedHotel.history.map((item) => {
                const isApprove = item.newStatus === "APPROVED";
                const isReject = item.newStatus === "REJECTED";
                const isRevision = item.newStatus === "NEEDS_REVISION";

                return (
                  <div key={item.id} className="relative">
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
                        <div className="font-black text-slate-900 text-sm">{item.action}</div>
                        <span className="font-mono text-slate-500 font-semibold">
                          🕒 {item.timestamp}
                        </span>
                      </div>

                      <div className="flex flex-wrap items-center gap-3 text-slate-600">
                        <span>
                          Thực hiện bởi: <strong className="text-slate-900">{item.actorName}</strong>
                        </span>
                        {item.previousStatus && (
                          <span>
                            Trạng thái:{" "}
                            <span className="font-mono font-bold text-slate-700">
                              {item.previousStatus}
                            </span>{" "}
                            →{" "}
                            <span className="font-mono font-bold text-blue-700">
                              {item.newStatus}
                            </span>
                          </span>
                        )}
                      </div>

                      {(item.reason || item.note) && (
                        <div className="mt-2 p-2.5 rounded-lg bg-white border border-slate-200/70 text-slate-700">
                          {item.reason && (
                            <div>
                              <strong>Lý do:</strong> {item.reason}
                            </div>
                          )}
                          {item.note && (
                            <div>
                              <strong>Ghi chú:</strong> {item.note}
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

        {/* ── SECTION 5: KHU VỰC THAO TÁC XÉT DUYỆT CỦA ADMIN (STICKY BAR) ──── */}
        <div className="fixed bottom-0 left-0 right-0 lg:left-64 z-30 bg-white/95 backdrop-blur-md border-t border-slate-200 shadow-lg px-6 py-3.5">
          <div className="max-w-7xl mx-auto flex flex-col sm:flex-row items-center justify-between gap-3">
            <div className="flex items-center gap-3 text-xs">
              <span className="font-bold text-slate-900">{selectedHotel.name}</span>
              <span
                className={`px-2.5 py-0.5 rounded-full text-[11px] font-bold border ${statusBadge.bg}`}
              >
                {statusBadge.label}
              </span>
              <span className="hidden md:inline text-slate-500">
                Checklist: <strong>{checklistStats.validCount}/{checklistStats.total}</strong> hợp lệ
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
                ⚠ Yêu cầu bổ sung hồ sơ
              </button>

              <button
                type="button"
                onClick={() => setShowApproveModal(true)}
                className="px-5 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold shadow-xs transition-colors"
              >
                ✓ Phê duyệt khách sạn
              </button>
            </div>
          </div>
        </div>

        {/* ── LIGHTBOX MODAL (TAB 3) ───────────────────────────────────────── */}
        {lightboxIndex !== null && filteredImages[lightboxIndex] && (
          <div className="fixed inset-0 z-50 bg-slate-950/85 backdrop-blur-xs flex items-center justify-center p-4">
            <div className="relative max-w-4xl w-full bg-slate-900 rounded-2xl overflow-hidden border border-slate-700 shadow-2xl">
              <div className="flex items-center justify-between px-4 py-3 bg-slate-900 border-b border-slate-800 text-white text-xs">
                <div>
                  <span className="px-2 py-0.5 rounded bg-blue-600 font-bold mr-2">
                    {filteredImages[lightboxIndex].category}
                  </span>
                  <span className="font-bold">{filteredImages[lightboxIndex].caption}</span>
                </div>
                <div className="flex items-center gap-3">
                  <span className="text-slate-400">
                    {lightboxIndex + 1} / {filteredImages.length}
                  </span>
                  <button
                    type="button"
                    onClick={() => setLightboxIndex(null)}
                    className="px-2.5 py-1 rounded-lg bg-slate-800 hover:bg-slate-700 text-white font-bold"
                  >
                    Đóng ✕
                  </button>
                </div>
              </div>

              <div className="relative h-[65vh] flex items-center justify-center bg-black">
                <img
                  src={filteredImages[lightboxIndex].url}
                  alt={filteredImages[lightboxIndex].caption}
                  className="max-h-full max-w-full object-contain"
                />

                {filteredImages.length > 1 && (
                  <>
                    <button
                      type="button"
                      onClick={() =>
                        setLightboxIndex(
                          (lightboxIndex - 1 + filteredImages.length) % filteredImages.length
                        )
                      }
                      className="absolute left-4 w-10 h-10 rounded-full bg-slate-900/80 hover:bg-blue-600 text-white font-bold flex items-center justify-center"
                    >
                      ←
                    </button>
                    <button
                      type="button"
                      onClick={() =>
                        setLightboxIndex((lightboxIndex + 1) % filteredImages.length)
                      }
                      className="absolute right-4 w-10 h-10 rounded-full bg-slate-900/80 hover:bg-blue-600 text-white font-bold flex items-center justify-center"
                    >
                      →
                    </button>
                  </>
                )}
              </div>
            </div>
          </div>
        )}

        {/* ── DOCUMENT PREVIEW MODAL (TAB 6) ───────────────────────────────── */}
        {previewDoc && (
          <div className="fixed inset-0 z-50 bg-slate-900/70 backdrop-blur-xs flex items-center justify-center p-4">
            <div className="bg-white rounded-2xl max-w-3xl w-full overflow-hidden border border-slate-200 shadow-2xl">
              <div className="flex items-center justify-between px-5 py-3.5 border-b border-slate-200">
                <div>
                  <h3 className="text-sm font-black text-slate-900">{previewDoc.name}</h3>
                  <p className="text-[11px] text-slate-500 font-mono">
                    {previewDoc.fileName} • Định dạng {previewDoc.fileFormat}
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
                  src={previewDoc.fileUrl}
                  alt={previewDoc.name}
                  className="max-h-[52vh] object-contain rounded-lg border border-slate-300 shadow-xs bg-white"
                />
                <div className="mt-3 text-xs text-slate-600 text-center">
                  Bản sao chứng từ điện tử do đối tác <strong>{selectedHotel.partnerName}</strong> tải lên ngày {previewDoc.uploadedAt}.
                </div>
              </div>

              <div className="px-5 py-3.5 bg-white border-t border-slate-200 flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() => {
                      handleUpdateLegalDoc(previewDoc.id, { status: "VALID" });
                      setPreviewDoc(null);
                      toast.success(`Đã đánh dấu "${previewDoc.name}" là Hợp lệ!`);
                    }}
                    className="px-3 py-1.5 rounded-lg bg-emerald-600 hover:bg-emerald-700 text-white text-xs font-bold"
                  >
                    ✓ Đánh dấu Hợp lệ
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      handleUpdateLegalDoc(previewDoc.id, { status: "NEEDS_REVISION" });
                      setPreviewDoc(null);
                      toast.info(`Đã đánh dấu "${previewDoc.name}" cần bổ sung.`);
                    }}
                    className="px-3 py-1.5 rounded-lg bg-amber-500 hover:bg-amber-600 text-white text-xs font-bold"
                  >
                    ⚠ Cần bổ sung
                  </button>
                </div>
                <a
                  href={previewDoc.fileUrl}
                  download={previewDoc.fileName}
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

        {/* ── MODAL A: XÁC NHẬN PHÊ DUYỆT (APPROVE) ────────────────────────── */}
        {showApproveModal && (
          <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-xs flex items-center justify-center p-4">
            <div className="bg-white rounded-2xl max-w-md w-full p-6 border border-slate-200 shadow-xl space-y-4">
              <div className="flex items-center justify-between">
                <h3 className="text-base font-black text-slate-900">
                  Xác nhận Phê duyệt Khách sạn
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
                  <span className="text-slate-500">Khách sạn:</span>{" "}
                  <strong className="text-slate-900">{selectedHotel.name}</strong> (
                  {selectedHotel.code})
                </div>
                <div>
                  <span className="text-slate-500">Đối tác đăng ký:</span>{" "}
                  <strong className="text-slate-900">{selectedHotel.partnerName}</strong>
                </div>
                <div>
                  <span className="text-slate-500">Hạng sao &amp; Quy mô:</span>{" "}
                  <strong className="text-slate-900">
                    {selectedHotel.starRating} Sao • {selectedHotel.roomTypesCount} hạng phòng (
                    {selectedHotel.totalKeys} phòng)
                  </strong>
                </div>
              </div>

              <div className="p-3.5 rounded-xl bg-blue-50 border border-blue-200 text-xs text-blue-900">
                <strong>Lưu ý xác nhận:</strong> Sau khi phê duyệt, trạng thái khách sạn sẽ chuyển sang{" "}
                <strong>APPROVED</strong>, thông báo kết quả cho Partner và cho phép hiển thị mở bán trên nền tảng MeGo.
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
                  className="px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold shadow-xs disabled:opacity-50"
                >
                  {submittingDecision ? "Đang xử lý..." : "✓ Xác nhận phê duyệt"}
                </button>
              </div>
            </div>
          </div>
        )}

        {/* ── MODAL B: YÊU CẦU BỔ SUNG HỒ SƠ (NEEDS_REVISION) ──────────────── */}
        {showRevisionModal && (
          <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-xs flex items-center justify-center p-4">
            <div className="bg-white rounded-2xl max-w-lg w-full p-6 border border-slate-200 shadow-xl space-y-4 max-h-[90vh] overflow-y-auto">
              <div className="flex items-center justify-between">
                <h3 className="text-base font-black text-slate-900">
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
                Chọn các hạng mục cần chỉnh sửa/bổ sung và nhập hướng dẫn chi tiết gửi tới Partner{" "}
                <strong>{selectedHotel.partnerName}</strong>.
              </p>

              <div className="space-y-2">
                <div className="text-xs font-bold text-slate-800">
                  Chọn các hạng mục cần bổ sung:
                </div>
                <div className="grid grid-cols-1 gap-1.5 max-h-44 overflow-y-auto p-2.5 rounded-xl bg-slate-50 border border-slate-200">
                  {REVISION_CATEGORY_OPTIONS.map((item) => {
                    const checked = selectedRevisionItems.includes(item);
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
                              setSelectedRevisionItems((prev) => [...prev, item]);
                            } else {
                              setSelectedRevisionItems((prev) => prev.filter((i) => i !== item));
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
                  placeholder="Nhập rõ các giấy tờ hoặc thông tin Partner cần cập nhật lại..."
                  className="w-full p-3 rounded-xl border border-slate-200 text-xs text-slate-800 focus:outline-none focus:ring-2 focus:ring-blue-500/20"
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

        {/* ── MODAL C: XÁC NHẬN TỪ CHỐI (REJECT) ───────────────────────────── */}
        {showRejectModal && (
          <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-xs flex items-center justify-center p-4">
            <div className="bg-white rounded-2xl max-w-lg w-full p-6 border border-slate-200 shadow-xl space-y-4">
              <div className="flex items-center justify-between">
                <h3 className="text-base font-black text-rose-700">
                  Từ chối Hồ sơ Đăng ký Khách sạn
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
                Bạn đang thực hiện từ chối hồ sơ khách sạn <strong>{selectedHotel.name}</strong>. Vui lòng chọn hoặc nhập lý do từ chối bắt buộc.
              </p>

              <div className="space-y-1.5">
                <label className="text-xs font-bold text-slate-800 block">
                  Nhóm lý do từ chối phổ biến
                </label>
                <select
                  value={rejectReasonPreset}
                  onChange={(e) => setRejectReasonPreset(e.target.value)}
                  aria-label="Nhóm lý do từ chối"
                  className="w-full p-2.5 rounded-xl border border-slate-200 text-xs text-slate-800 bg-slate-50"
                >
                  <option value="">-- Chọn lý do từ chối --</option>
                  {REJECTION_REASON_PRESETS.map((r) => (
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
                  value={rejectCustomNote}
                  onChange={(e) => setRejectCustomNote(e.target.value)}
                  placeholder="Nhập lý do cụ thể để lưu vào lịch sử xét duyệt và thông báo cho Partner..."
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
  // RENDER 2: LIST VIEW (TRANG DANH SÁCH XÉT DUYỆT KHÁCH SẠN)
  // ══════════════════════════════════════════════════════════════════════════
  return (
    <div className="space-y-6">
      {/* A. Tiêu đề trang */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-2 border-b border-slate-200/60">
        <div>
          <div className="text-[11px] font-semibold text-slate-400 mb-1">
            Điều hành &amp; Đối tác &gt; Quản lý Khách sạn
          </div>
          <h1 className="text-xl sm:text-2xl font-black text-slate-900 tracking-tight">
            Xét duyệt khách sạn
          </h1>
          <p className="text-xs text-slate-500 mt-1">
            Quản lý và kiểm tra hồ sơ đăng ký khách sạn từ các đối tác trên nền tảng MeGo.
          </p>
        </div>

        <button
          type="button"
          onClick={() => fetchHotels(true)}
          disabled={loading}
          className="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white text-xs font-bold rounded-xl shadow-xs transition-colors flex items-center gap-1.5 w-fit disabled:opacity-60"
        >
          <span>🔄</span>
          <span>{loading ? "Đang tải..." : "Làm mới dữ liệu"}</span>
        </button>
      </div>

      {/* B. 5 Thẻ thống kê */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3.5">
        {[
          {
            key: "ALL",
            title: "Tổng số khách sạn",
            value: stats.total,
            desc: "Hồ sơ đăng ký toàn sàn",
            icon: "🏨",
            accent: "border-slate-200/80",
            valCls: "text-slate-900",
          },
          {
            key: "PENDING",
            title: "Chờ xét duyệt",
            value: stats.pending,
            desc: "Hồ sơ mới cần thẩm định",
            icon: "⏳",
            accent: "border-amber-200/80",
            valCls: "text-amber-600",
          },
          {
            key: "APPROVED",
            title: "Đã phê duyệt",
            value: stats.approved,
            desc: "Đang hiển thị mở bán",
            icon: "✅",
            accent: "border-emerald-200/80",
            valCls: "text-emerald-600",
          },
          {
            key: "NEEDS_REVISION",
            title: "Yêu cầu bổ sung",
            value: stats.needsRevision,
            desc: "Chờ đối tác cập nhật",
            icon: "📝",
            accent: "border-blue-200/80",
            valCls: "text-blue-600",
          },
          {
            key: "REJECTED",
            title: "Đã từ chối",
            value: stats.rejected,
            desc: "Không đạt chuẩn pháp lý",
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

      {/* C. Thanh tìm kiếm và bộ lọc */}
      <div className="bg-white p-4 rounded-2xl border border-slate-200/80 shadow-2xs space-y-3 text-xs">
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3">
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
              placeholder="Tìm theo tên khách sạn, mã #HTL-, tên đối tác..."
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
            aria-label="Lọc theo trạng thái xét duyệt"
            className="px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl text-slate-700 font-semibold focus:outline-none focus:ring-2 focus:ring-blue-500/20"
          >
            <option value="ALL">Tất cả trạng thái ({hotels.length})</option>
            <option value="PENDING">PENDING — Chờ xét duyệt</option>
            <option value="APPROVED">APPROVED — Đã phê duyệt</option>
            <option value="NEEDS_REVISION">NEEDS_REVISION — Yêu cầu bổ sung</option>
            <option value="REJECTED">REJECTED — Đã từ chối</option>
          </select>

          {/* City Filter */}
          <select
            value={cityFilter}
            onChange={(e) => {
              setCityFilter(e.target.value);
              setCurrentPage(1);
            }}
            aria-label="Lọc theo tỉnh thành phố"
            className="px-3 py-2 bg-slate-50 border border-slate-200 rounded-xl text-slate-700 font-semibold focus:outline-none focus:ring-2 focus:ring-blue-500/20"
          >
            <option value="ALL">Tất cả tỉnh/thành phố</option>
            {availableCities.map((c) => (
              <option key={c} value={c}>
                {c}
              </option>
            ))}
          </select>

          {/* Date Filter & Clear */}
          <div className="flex items-center gap-2">
            <input
              type="date"
              value={dateFilter}
              onChange={(e) => {
                setDateFilter(e.target.value);
                setCurrentPage(1);
              }}
              aria-label="Lọc theo ngày gửi hồ sơ"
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

        {/* Sort & Result Counter */}
        <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-slate-100 text-[11px] text-slate-500">
          <div>
            Hiển thị <strong>{paginatedHotels.length}</strong> /{" "}
            <strong>{filteredHotels.length}</strong> hồ sơ khách sạn phù hợp
          </div>
          <div className="flex items-center gap-2">
            <span>Sắp xếp:</span>
            <select
              value={sortBy}
              onChange={(e) => setSortBy(e.target.value as any)}
              aria-label="Sắp xếp danh sách khách sạn"
              className="px-2 py-1 rounded-lg bg-slate-50 border border-slate-200 text-slate-700 font-bold"
            >
              <option value="newest">Ngày gửi: Mới nhất</option>
              <option value="oldest">Ngày gửi: Cũ nhất</option>
              <option value="stars_desc">Hạng sao: Cao → Thấp</option>
              <option value="name_asc">Tên khách sạn: A → Z</option>
            </select>
          </div>
        </div>
      </div>

      {/* D. Bảng danh sách khách sạn */}
      <div className="bg-white rounded-2xl border border-slate-200/80 shadow-2xs overflow-hidden">
        {paginatedHotels.length === 0 ? (
          <div className="p-12 text-center space-y-3">
            <div className="text-3xl">🏨</div>
            <div className="text-sm font-black text-slate-800">
              Không tìm thấy hồ sơ khách sạn nào phù hợp
            </div>
            <p className="text-xs text-slate-500 max-w-md mx-auto">
              Thử thay đổi từ khóa tìm kiếm, trạng thái xét duyệt hoặc nhấn Xóa bộ lọc để xem toàn bộ danh sách.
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
                  <th className="py-3.5 px-4">Khách sạn</th>
                  <th className="py-3.5 px-4">Đối tác</th>
                  <th className="py-3.5 px-4">Địa điểm</th>
                  <th className="py-3.5 px-4">Hạng sao</th>
                  <th className="py-3.5 px-4">Ngày đăng ký</th>
                  <th className="py-3.5 px-4">Trạng thái</th>
                  <th className="py-3.5 px-4 text-right">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {paginatedHotels.map((hotel) => {
                  const badge = getStatusBadge(hotel.status);
                  return (
                    <tr
                      key={hotel.id}
                      onClick={() => handleOpenDetail(hotel)}
                      className="hover:bg-slate-50/80 transition-colors cursor-pointer"
                    >
                      {/* Khách sạn: Ảnh đại diện, tên, mã khách sạn */}
                      <td className="py-3.5 px-4">
                        <div className="flex items-center gap-3">
                          <div className="w-14 h-11 rounded-lg overflow-hidden bg-slate-100 border border-slate-200 shrink-0">
                            <img
                              src={hotel.thumbnailUrl}
                              alt={hotel.name}
                              className="w-full h-full object-cover"
                            />
                          </div>
                          <div>
                            <div className="font-bold text-slate-900 hover:text-blue-600 transition-colors">
                              {hotel.name}
                            </div>
                            <div className="text-[11px] text-slate-400 flex items-center gap-1.5 mt-0.5">
                              <span className="font-mono font-bold text-blue-700">{hotel.code}</span>
                              <span>•</span>
                              <span>{hotel.propertyType}</span>
                            </div>
                          </div>
                        </div>
                      </td>

                      {/* Đối tác: Tên Partner, email */}
                      <td className="py-3.5 px-4">
                        <div className="font-bold text-slate-800">{hotel.partnerName}</div>
                        <div className="text-[11px] text-slate-500">
                          {hotel.partnerRepName} • {hotel.partnerEmail}
                        </div>
                      </td>

                      {/* Địa điểm: Tỉnh/thành phố */}
                      <td className="py-3.5 px-4">
                        <div className="font-bold text-slate-800">{hotel.city}</div>
                        <div className="text-[11px] text-slate-400 line-clamp-1 max-w-[180px]">
                          {hotel.district}
                        </div>
                      </td>

                      {/* Hạng sao đề xuất */}
                      <td className="py-3.5 px-4">
                        <div className="text-amber-500 font-bold text-xs">
                          {"★".repeat(hotel.starRating)}{" "}
                          <span className="text-slate-700">({hotel.starRating} Sao)</span>
                        </div>
                        <div className="text-[11px] text-slate-400">
                          {hotel.roomTypesCount} hạng phòng • {hotel.totalKeys} phòng
                        </div>
                      </td>

                      {/* Ngày đăng ký */}
                      <td className="py-3.5 px-4 font-mono text-slate-600">
                        {hotel.submittedAt}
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
                          onClick={() => handleOpenDetail(hotel)}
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
        {filteredHotels.length > 0 && (
          <div className="px-4 py-3 bg-slate-50/60 border-t border-slate-200/70 flex items-center justify-between text-xs text-slate-500">
            <div>
              Trang <strong>{currentPage}</strong> / <strong>{totalPages}</strong> (Tổng{" "}
              {filteredHotels.length} khách sạn)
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
export default AdminHotelsPage;
