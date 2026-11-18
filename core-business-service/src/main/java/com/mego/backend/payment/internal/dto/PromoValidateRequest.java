package com.mego.backend.payment.internal.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromoValidateRequest {
    @NotBlank(message = "Vui lòng nhập mã khuyến mãi.")
    private String code;

    @NotBlank(message = "Vui lòng chọn khách sạn.")
    private String hotelId;

    private String roomTypeId;

    @NotNull(message = "Vui lòng chọn ngày nhận phòng.")
    private LocalDate checkIn;

    @NotNull(message = "Vui lòng chọn ngày trả phòng.")
    private LocalDate checkOut;

    @Builder.Default
    @Min(value = 1, message = "Số phòng tối thiểu là 1.")
    private int rooms = 1;
}
