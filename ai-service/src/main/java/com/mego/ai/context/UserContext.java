package com.mego.ai.context;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Thông tin định danh người dùng được dựng trực tiếp từ các header đã xác thực của API Gateway:
 * {@code X-User-Id}, {@code X-User-Role}, {@code X-Partner-Id}, {@code X-Session-Id}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserContext {

    private Long userId;
    @Builder.Default
    private Role role = Role.CUSTOMER;
    private Long partnerId;
    private String sessionId;

    /**
     * Khởi tạo đối tượng UserContext từ các header định danh do API Gateway truyền xuống.
     */
    public static UserContext fromHeaders(
            Long headerUserId,
            String headerUserRole,
            Long headerPartnerId,
            String headerSessionId
    ) {
        Role resolvedRole = Role.fromHeader(headerUserRole);
        return UserContext.builder()
                .userId(headerUserId)
                .role(resolvedRole)
                .partnerId(resolvedRole == Role.PARTNER ? headerPartnerId : null)
                .sessionId(headerSessionId)
                .build();
    }

    /**
     * Trả về tên chuỗi của role hiện tại (mặc định là CUSTOMER nếu null).
     */
    public String roleName() {
        return (role != null ? role : Role.CUSTOMER).name();
    }
}
