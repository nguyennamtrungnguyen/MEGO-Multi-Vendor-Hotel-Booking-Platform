package com.mego.tracking.dto;


import com.mego.tracking.document.*;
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

