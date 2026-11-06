package com.mego.backend.shared.internalapi;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InternalRealtimeContextRequest {

    private List<Long> hotelIds;
    private String checkIn;
    private String checkOut;
    private Integer guests;
    private String role;
}

