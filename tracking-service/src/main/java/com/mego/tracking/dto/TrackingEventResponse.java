package com.mego.tracking.dto;


import com.mego.tracking.document.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrackingEventResponse {
    private boolean success;
    private int acceptedCount;
    private List<String> eventIds;
}

