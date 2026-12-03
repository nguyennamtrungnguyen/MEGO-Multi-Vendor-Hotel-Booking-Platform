package com.mego.backend.payment.internal.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateBankTransferBookingRequest {

    @NotBlank(message = "Vui lòng chọn khách sạn.")
    private String hotelId;

    @NotBlank(message = "Vui lòng chọn loại phòng.")
    private String roomTypeId;

    @NotNull(message = "Vui lòng chọn ngày nhận phòng.")
    private LocalDate checkIn;

    @NotNull(message = "Vui lòng chọn ngày trả phòng.")
    private LocalDate checkOut;

    @Builder.Default
    @Min(value = 1, message = "Số phòng tối thiểu là 1.")
    private int rooms = 1;

    @Builder.Default
    @Min(value = 1, message = "Số người lớn tối thiểu là 1.")
    private int adults = 2;

    @Builder.Default
    @Min(value = 0, message = "Số trẻ em không hợp lệ.")
    private int children = 0;

    @NotBlank(message = "Vui lòng nhập họ tên người nhận phòng.")
    private String guestName;

    @NotBlank(message = "Vui lòng nhập số điện thoại liên hệ.")
    private String guestPhone;

    private String guestCitizenId;

    private String bookerName;

    private String bookerPhone;

    private String bookerCitizenId;

    @Email(message = "Email không hợp lệ.")
    private String guestEmail;

    private String specialRequest;

    private String expectedArrival;

    private String promoCode;

    private boolean useMeGoPoints;

    private boolean bookingForOther;

    private boolean confirmDuplicateBooking;

    private java.util.List<ExtraRoomItem> extraRooms;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExtraRoomItem {
        private String roomTypeId;
        private int rooms;
        private int adults;
    }

    private Long subtotal;

    private Long taxes;

    private Long discount;

    private Long total;
}
