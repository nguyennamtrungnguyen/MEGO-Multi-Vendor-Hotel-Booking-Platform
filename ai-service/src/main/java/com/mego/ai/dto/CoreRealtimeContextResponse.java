package com.mego.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class CoreRealtimeContextResponse {

    private String verifiedContext;

    @Builder.Default
    private List<CoreHotelDto> hotels = new ArrayList<>();

    @Builder.Default
    private Boolean fallback = false;

    /**
     * Kiểm tra xem phản hồi có đang ở chế độ dự phòng (fallback) do Core lỗi/timeout hay không.
     */
    public boolean isFallback() {
        return Boolean.TRUE.equals(fallback);
    }
}

