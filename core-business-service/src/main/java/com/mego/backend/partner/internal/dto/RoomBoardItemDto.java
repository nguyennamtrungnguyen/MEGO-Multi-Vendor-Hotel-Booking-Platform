package com.mego.backend.partner.internal.dto;

import com.mego.backend.inventory.internal.domain.RoomStatus;
import lombok.*;

/** Một phòng vật lý trên sơ đồ phòng, kèm khách đang ở (nếu có). */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RoomBoardItemDto {
    private Long id;
    private Long roomTypeId;
    private String roomTypeName;
    private String roomNumber;
    private Integer floor;
    private RoomStatus status;

    /** Đơn đang ở trong phòng (CHECKED_IN); null nếu phòng không có khách. */
    private Long bookingId;
    private String bookingCode;
    private String guestName;
    /** yyyy-MM-dd */
    private String checkIn;
    /** yyyy-MM-dd */
    private String checkOut;
}
