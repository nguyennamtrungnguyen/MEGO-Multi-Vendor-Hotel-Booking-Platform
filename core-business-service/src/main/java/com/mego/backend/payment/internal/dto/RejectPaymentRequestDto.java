package com.mego.backend.payment.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RejectPaymentRequestDto {
    @NotBlank(message = "Vui lòng nhập lý do từ chối.")
    @Size(max = 500, message = "Lý do từ chối tối đa 500 ký tự.")
    private String reason;
}
