package com.mego.backend.admin.internal.dto;

import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminRoleDto {
    private String id;
    private String code;
    private String name;
    private String accessLevel;
    private String description;
    private int userCount;
    private boolean isActive;
    private boolean isSystemRoot;
    private List<String> permissions;
}

