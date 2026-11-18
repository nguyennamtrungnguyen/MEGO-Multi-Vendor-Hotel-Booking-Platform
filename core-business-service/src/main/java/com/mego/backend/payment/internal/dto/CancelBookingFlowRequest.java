package com.mego.backend.payment.internal.dto;

import jakarta.validation.constraints.Size;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CancelBookingFlowRequest {
    @Size(max = 500, message = "Lý do hủy tối đa 500 ký tự.")
    private String reason;
}
