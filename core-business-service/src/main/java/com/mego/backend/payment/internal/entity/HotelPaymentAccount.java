package com.mego.backend.payment.internal.entity;

import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "payment_hotel_accounts",
        uniqueConstraints = @UniqueConstraint(name = "uq_payment_account_hotel", columnNames = "hotel_id")
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HotelPaymentAccount extends BaseEntity {

    @Column(name = "hotel_id", nullable = false)
    private Long hotelId;

    @Column(name = "bank_code", nullable = false, length = 30)
    private String bankCode;

    @Column(name = "bank_name", nullable = false, length = 120)
    private String bankName;

    @Column(name = "account_no", nullable = false, length = 50)
    private String accountNo;

    @Column(name = "account_name", nullable = false, length = 150)
    private String accountName;

    @Column(name = "qr_image_url", length = 1000)
    private String qrImageUrl;
}
