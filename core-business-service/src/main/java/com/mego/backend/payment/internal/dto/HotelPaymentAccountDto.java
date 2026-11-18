package com.mego.backend.payment.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HotelPaymentAccountDto {
    private Long hotelId;

    @NotBlank(message = "Mã ngân hàng không được để trống.")
    @Size(max = 30)
    private String bankCode;

    @NotBlank(message = "Tên ngân hàng không được để trống.")
    @Size(max = 120)
    private String bankName;

    @NotBlank(message = "Số tài khoản không được để trống.")
    @Size(max = 50)
    private String accountNo;

    @NotBlank(message = "Tên chủ tài khoản không được để trống.")
    @Size(max = 150)
    private String accountName;

    @Size(max = 1000)
    private String qrImageUrl;

    private LocalDateTime updatedAt;
}
