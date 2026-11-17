package com.mego.backend.hotel.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HotelReviewDto {
    private String id;
    private String authorName;
    private int rating;
    private String ratingText;
    private String stayDate;
    private String roomType;
    private String travelerType;
    private String comment;
    private int cleanliness;
    private int service;
    private int amenities;
    private int location;
    private int value;
}
