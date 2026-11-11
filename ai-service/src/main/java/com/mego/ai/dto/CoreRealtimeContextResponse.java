package com.mego.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CoreRealtimeContextResponse {

    private String verifiedContext;

    @Builder.Default
    private List<CoreHotelDto> hotels = new ArrayList<>();

    @Builder.Default
    private boolean fallback = false;
}

