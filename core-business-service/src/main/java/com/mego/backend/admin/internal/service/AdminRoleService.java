package com.mego.backend.admin.internal.service;

import com.mego.backend.admin.internal.dto.AdminRoleDto;
import com.mego.backend.admin.internal.dto.RolePermissionModuleDto;
import com.mego.backend.admin.internal.dto.UpdateRolePermissionsRequest;
import com.mego.backend.admin.internal.entity.AdminRole;
import com.mego.backend.admin.internal.repository.AdminRoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminRoleService {

    private final AdminRoleRepository adminRoleRepository;
    private final AdminAuditLogService auditLogService;

    // Cache cấu hình phân quyền theo roleId
    private final ConcurrentHashMap<String, List<RolePermissionModuleDto>> rolePermissionsCache = new ConcurrentHashMap<>();

    private List<RolePermissionModuleDto> createDefaultPermissionModules() {
        RolePermissionModuleDto m1 = RolePermissionModuleDto.builder()
                .id("m-01")
                .moduleCode("PARTNER_HOTEL")
                .moduleName("1. Module Đối tác & Khách sạn (Partner & Hotel)")
                .subtitle("Quản lý định danh cơ sở lưu trú, hợp đồng và tình trạng kinh doanh")
                .badgeText("3/4 Đã bật")
                .badgeType("info")
                .permissions(new ArrayList<>(List.of(
                        new RolePermissionModuleDto.PermissionItemDto("p-101", "VIEW_HOTEL_LIST", "Xem danh sách & hồ sơ khách sạn", "Quyền xem dữ liệu vị trí, hạng phòng và thông tin cơ sở lưu trú.", true, false),
                        new RolePermissionModuleDto.PermissionItemDto("p-102", "APPROVE_ONBOARDING", "Duyệt hồ sơ Onboarding đối tác mới", "Phê duyệt giấy phép, mã voucher P21 và mở quyền đăng tải phòng.", true, false),
                        new RolePermissionModuleDto.PermissionItemDto("p-103", "SUSPEND_HOTEL", "Khóa tạm thời / Mở khóa cơ sở khách sạn", "Đình chỉ quy trình đặt phòng khi có tranh chấp hoặc sự cố an ninh.", false, true),
                        new RolePermissionModuleDto.PermissionItemDto("p-104", "EDIT_STAR_METADATA", "Chỉnh sửa phân hạng sao & tiện ích", "Can thiệp metadata sao, tiêu chuẩn dịch vụ và hotline hỗ trợ.", true, false)
                )))
                .build();

        RolePermissionModuleDto m2 = RolePermissionModuleDto.builder()
                .id("m-02")
                .moduleCode("PROMOTIONS")
                .moduleName("2. Module Khuyến mại sàn (Promotions & Campaigns)")
                .subtitle("Vận hành voucher toàn sàn, flash sale và chiến dịch kích cầu")
                .badgeText("2/3 Đã bật")
                .badgeType("info")
                .permissions(new ArrayList<>(List.of(
                        new RolePermissionModuleDto.PermissionItemDto("p-201", "CREATE_VOUCHER", "Tạo Voucher toàn sàn", "Tạo mã giảm giá và đợt flash-sale toàn nền tảng.", true, false),
                        new RolePermissionModuleDto.PermissionItemDto("p-202", "EDIT_BUDGET", "Sửa ngân sách & hạn mức", "Cập nhật hạn mức ngân sách voucher sàn áp dụng cho chuỗi.", true, false),
                        new RolePermissionModuleDto.PermissionItemDto("p-203", "DISABLE_VOUCHER", "Hủy / Dừng mã giảm giá", "Dừng khẩn cấp voucher khi phát hiện lạm dụng hoặc gian lận.", false, true)
                )))
                .build();

        RolePermissionModuleDto m3 = RolePermissionModuleDto.builder()
                .id("m-03")
                .moduleCode("REVIEWS_FEEDBACK")
                .moduleName("3. Kiểm duyệt đánh giá & Khiếu nại (Reviews & Reports)")
                .subtitle("Giám sát nội dung người dùng, xử lý tranh chấp và báo cáo vi phạm tiêu chuẩn cộng đồng")
                .badgeText("3/3 Đã bật")
                .badgeType("success")
                .permissions(new ArrayList<>(List.of(
                        new RolePermissionModuleDto.PermissionItemDto("p-301", "VIEW_REPORTS", "Xem báo cáo khiếu nại đánh giá", "Truy cập hàng đợi xử lý đánh giá xấu bị báo cáo.", true, false),
                        new RolePermissionModuleDto.PermissionItemDto("p-302", "HIDE_REVIEW", "Ẩn đánh giá & Bảo vệ chỉ số", "Thực hiện ẩn nội dung đánh giá sai lệch, trả đũa.", true, false),
                        new RolePermissionModuleDto.PermissionItemDto("p-303", "WARN_USER", "Gửi cảnh báo / Khóa quyền bình luận", "Cảnh cáo tài khoản tung tin giả hoặc xúc phạm nhân phẩm.", true, true)
                )))
                .build();

        RolePermissionModuleDto m4 = RolePermissionModuleDto.builder()
                .id("m-04")
                .moduleCode("FINANCE_PAYOUT")
                .moduleName("4. Kế toán & Đối soát hoa hồng sàn (Finance & Payout)")
                .subtitle("Quản lý dòng tiền GMV, đối soát công nợ đối tác và ký duyệt lệnh chi trả")
                .badgeText("1/3 Đã bật")
                .badgeType("warning")
                .permissions(new ArrayList<>(List.of(
                        new RolePermissionModuleDto.PermissionItemDto("p-401", "VIEW_FINANCE_STAT", "Xem thống kê dòng tiền GMV sàn", "Báo cáo tổng doanh số và số dư công nợ.", true, false),
                        new RolePermissionModuleDto.PermissionItemDto("p-402", "APPROVE_PAYOUT", "Ký duyệt lệnh chi trả Payout", "Duyệt chuyển khoản ngân hàng hoa hồng định kỳ thứ 4.", false, true),
                        new RolePermissionModuleDto.PermissionItemDto("p-403", "EXPORT_TAX_REPORT", "Xuất bảng kê thuế GTGT & Hóa đơn", "Trích xuất tệp dữ liệu kế toán phục vụ quyết toán thuế.", false, false)
                )))
                .build();

        return new ArrayList<>(List.of(m1, m2, m3, m4));
    }

    public List<AdminRoleDto> getAllRoles() {
        List<AdminRole> dbRoles = adminRoleRepository.findAll();
        if (dbRoles.isEmpty()) {
            // Seed mặc định các vai trò chuẩn
            AdminRole r1 = AdminRole.builder().code("SUPER_ADMIN").name("Super Admin").accessLevel("Root L4").description("Nắm toàn bộ đặc quyền cao nhất, quản trị toàn bộ cụm máy chủ, tài chính và phân quyền.").userCount(6).active(true).systemRoot(true).permissions(new ArrayList<>()).build();
            AdminRole r2 = AdminRole.builder().code("CONTENT_MOD").name("Content Moderator (Kiểm duyệt nội dung)").accessLevel("Vận hành nội dung").description("Chuyên trách kiểm duyệt đánh giá của khách hàng, hình ảnh phòng và hồ sơ khách sạn.").userCount(14).active(true).systemRoot(false).permissions(new ArrayList<>()).build();
            AdminRole r3 = AdminRole.builder().code("FINANCE_ADMIN").name("Finance Admin").accessLevel("Tài chính & Đối soát").description("Quản lý đối soát doanh thu, phê duyệt lệnh rút tiền Payout, xuất hóa đơn chứng từ.").userCount(8).active(true).systemRoot(false).permissions(new ArrayList<>()).build();
            AdminRole r4 = AdminRole.builder().code("CUSTOMER_SUPPORT").name("Customer Support").accessLevel("Hỗ trợ CSKH").description("Tiếp nhận ticket, hỗ trợ xử lý sự cố check-in/hủy phòng và giải đáp thắc mắc.").userCount(10).active(true).systemRoot(false).permissions(new ArrayList<>()).build();
            AdminRole r5 = AdminRole.builder().code("HOTEL_ONBOARDING").name("Hotel Onboarding").accessLevel("Thẩm định hồ sơ").description("Tiếp nhận hồ sơ đối tác mới P20, kiểm tra giấy phép kinh doanh/PCCC và duyệt niêm yết.").userCount(4).active(true).systemRoot(false).permissions(new ArrayList<>()).build();

            adminRoleRepository.saveAll(List.of(r1, r2, r3, r4, r5));
            dbRoles = adminRoleRepository.findAll();
        }

        List<AdminRoleDto> result = new ArrayList<>();
        for (AdminRole r : dbRoles) {
            result.add(AdminRoleDto.builder()
                    .id("r-" + String.format("%02d", r.getId()))
                    .code(r.getCode())
                    .name(r.getName())
                    .accessLevel(r.getAccessLevel())
                    .description(r.getDescription())
                    .userCount(r.getUserCount())
                    .isActive(r.isActive())
                    .isSystemRoot(r.isSystemRoot())
                    .build());
        }
        return result;
    }

    public List<RolePermissionModuleDto> getPermissionsByRoleId(String roleId) {
        return rolePermissionsCache.computeIfAbsent(roleId, k -> createDefaultPermissionModules());
    }

    @Transactional
    public List<RolePermissionModuleDto> updatePermissions(String roleId, UpdateRolePermissionsRequest request, String adminEmail) {
        List<RolePermissionModuleDto> updatedModules = request.getModules();
        if (updatedModules == null || updatedModules.isEmpty()) {
            updatedModules = createDefaultPermissionModules();
        }

        rolePermissionsCache.put(roleId, updatedModules);

        auditLogService.logAction(
                adminEmail != null ? adminEmail : "admin@mego.vn",
                "Cập nhật ma trận phân quyền",
                "ROLE",
                roleId,
                "Đã lưu ma trận phân quyền RBAC cho vai trò " + roleId
        );

        return updatedModules;
    }
}
