package com.mego.backend.customer.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerProfileDto {
    private String id;
    private String fullName;
    private String email;
    private String phone;
    private String birthDate;
    private String avatarUrl;
    private String gender;
    private String nationality;
    private String address;
}

