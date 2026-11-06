package com.mego.backend.partner.internal.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApplicationDocumentDto {
    private String category;
    private String fileName;
    private long size;
    private String mimeType;
    private String url;
}

