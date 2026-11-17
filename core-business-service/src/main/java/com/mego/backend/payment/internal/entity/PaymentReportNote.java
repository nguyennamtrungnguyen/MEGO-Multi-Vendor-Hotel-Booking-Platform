package com.mego.backend.payment.internal.entity;

import com.mego.backend.shared.persistence.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
        name = "payment_report_notes",
        indexes = {
                @Index(name = "idx_pay_rep_note_report_created", columnList = "report_id, created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentReportNote extends BaseEntity {

    @Column(name = "report_id", nullable = false)
    private Long reportId;

    @Column(name = "admin_id", nullable = false)
    private Long adminId;

    @Column(name = "note", nullable = false, columnDefinition = "TEXT")
    private String note;
}
