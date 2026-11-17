package com.mego.backend.payment.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AddReportNoteRequest {
    @NotBlank(message = "Nội dung ghi chú không được để trống.")
    @Size(max = 2000, message = "Ghi chú tối đa 2000 ký tự.")
    private String note;
}
