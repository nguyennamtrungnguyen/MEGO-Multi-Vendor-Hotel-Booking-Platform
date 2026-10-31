package com.mego.backend.shared.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PageResultDto<T> {
    private List<T> items;
    private long total;
    private int page;
    private int totalPages;
    private int limit;
}

