package com.mego.backend.shared.internalapi;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatBookingRequestDto {

    private Long roomDbId;

    @NotBlank(message = "Thiếu mã khách sạn")
    private String hotelId;

    @NotBlank(message = "Thiếu mã hạng phòng")
    private String roomId;

    @NotBlank(message = "Vui lòng chọn ngày nhận phòng")
    private String checkIn;

    @NotBlank(message = "Vui lòng chọn ngày trả phòng")
    private String checkOut;

    @Min(value = 1, message = "Số lượng phòng tối thiểu là 1")
    private int rooms;

    @Min(value = 1, message = "Số lượng khách tối thiểu là 1")
    private int adults;

    private int children;

    @NotBlank(message = "Vui lòng nhập họ tên người nhận phòng")
    private String fullName;

    @NotBlank(message = "Vui lòng nhập email liên hệ")
    private String email;

    @NotBlank(message = "Vui lòng nhập số điện thoại")
    private String phone;

    private String specialRequest;

    private String paymentMethod;
}

