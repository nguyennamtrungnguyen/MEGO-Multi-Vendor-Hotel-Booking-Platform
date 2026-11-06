package com.mego.backend.hotel.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HotelPolicyDto {
    private boolean freeCancellation;
    private boolean payAtHotel;
    private boolean breakfastIncluded;
    private String checkInTime;
    private String checkOutTime;
    private String childPolicy;
    private String petPolicy;
    private String otherRules;
}

