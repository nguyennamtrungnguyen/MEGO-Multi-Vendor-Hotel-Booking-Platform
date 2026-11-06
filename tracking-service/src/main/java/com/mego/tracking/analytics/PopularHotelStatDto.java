package com.mego.tracking.analytics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PopularHotelStatDto {
    private Long hotelId;
    private String hotelName;
    private long hotelViews;
    private long roomViews;
    private long bookingsConfirmed;
    private long popularityScore;
}

