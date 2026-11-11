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
public class CoreRealtimeContextRequest {

    @Builder.Default
    private List<Long> hotelIds = new ArrayList<>();

    private String checkIn;
    private String checkOut;
    private Integer guests;

    @Builder.Default
    private String role = "CUSTOMER";
}

