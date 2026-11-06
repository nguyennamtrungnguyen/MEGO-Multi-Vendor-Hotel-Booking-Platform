package com.mego.backend.chat.internal.dto;

import com.mego.backend.chat.internal.service.ChatService;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InternalHotelDetailDto {
    private Long id;
    private String name;
    private String slug;
    private String destinationName;
    private String province;
    private String address;
    private int starRating;
    private BigDecimal avgRating;
    private int reviewCount;
    private String checkInTime;
    private String checkOutTime;
    private BigDecimal distanceToCenterKm;
    private String description;
    private Integer freeCancelHours;
    private BigDecimal cancelFeePercent;
    private Boolean refundable;
    private Boolean allowPayAtHotel;
    private String childPolicy;
    private String petPolicy;
    private List<String> amenities;
    private List<ChatService.RoomRow> rooms;
}

