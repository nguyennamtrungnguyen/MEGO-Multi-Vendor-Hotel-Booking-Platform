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
public class InternalRealtimeContextResponse {

    private String verifiedContext;
    private List<InternalHotelDetailDto> hotels;
}

