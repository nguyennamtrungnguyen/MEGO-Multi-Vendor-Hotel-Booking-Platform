package com.mego.backend.admin.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReviewModerationActionRequest {
    private String action; // approve, hide, dismiss, warn_user
    private String note;
}

