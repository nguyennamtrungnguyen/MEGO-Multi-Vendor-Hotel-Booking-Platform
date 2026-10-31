package com.mego.backend.partner.internal.dto;

import com.mego.backend.auth.internal.domain.UserStatus;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PartnerStaffDto {
    private Long id;
    private Long userId;
    private String fullName;
    private String email;
    private String phone;
    private String position;
    private Long hotelId;
    private UserStatus status;
    private LocalDateTime lastLoginAt;
    private List<String> permissions;
}

