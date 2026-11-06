package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StaffRequest {
    private String fullName;
    private String email;
    private String phone;
    private String position;
    private Long hotelId;
    private List<String> permissions;
}

