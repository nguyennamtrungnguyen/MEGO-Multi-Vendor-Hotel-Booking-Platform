package com.mego.backend.customer.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewSubmitRequest {
    private String bookingId;
    private Integer rating;
    private String comment;
    private String title;
    private String travelerType;
    private List<String> photoUrls;
    private Integer cleanliness;
    private Integer service;
    private Integer amenities;
    private Integer location;
    private Integer value;
}

