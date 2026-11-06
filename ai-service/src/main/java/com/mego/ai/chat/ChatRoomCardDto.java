package com.mego.ai.chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatRoomCardDto {

    private Long roomDbId;
    private String hotelId;
    private String hotelName;
    private String city;
    private String address;
    private int stars;
    private BigDecimal rating;
    private String roomId;
    private String roomName;
    private String bedType;
    private BigDecimal areaM2;
    private int maxAdults;
    private int maxChildren;
    private BigDecimal pricePerNight;
    private int availableRooms;
    private String imageUrl;
    private boolean freeCancellation;
    private boolean payAtHotel;
}

