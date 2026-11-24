package com.mego.backend.admin.internal.dto;

import lombok.Data;

/** body: { referenceCode } – mã tham chiếu giao dịch hoàn tiền, bắt buộc. */
@Data
public class RefundCompleteRequest {
    private String referenceCode;
}
