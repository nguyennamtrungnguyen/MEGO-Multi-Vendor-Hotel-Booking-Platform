package com.mego.backend.payment.internal.dto;

import com.mego.backend.payment.internal.domain.PaymentReportResolution;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ResolvePaymentReportRequest {
    @NotNull(message = "Vui lòng chọn hướng xử lý khiếu nại.")
    private PaymentReportResolution resolution;

    @NotBlank(message = "Vui lòng nhập kết luận xử lý.")
    @Size(max = 1000, message = "Kết luận tối đa 1000 ký tự.")
    private String conclusion;
}
