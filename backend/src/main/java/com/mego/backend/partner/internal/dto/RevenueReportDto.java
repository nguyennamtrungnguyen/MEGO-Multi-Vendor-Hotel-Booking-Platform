package com.mego.backend.partner.internal.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RevenueReportDto {
    private String from;
    private String to;
    private BigDecimal commissionRate;
    private BigDecimal grossAmount;
    private BigDecimal commissionAmount;
    private BigDecimal netAmount;
    private BigDecimal surchargeAmount;
    private int completedStays;
    private BigDecimal adr;
    private BigDecimal revpar;
    private double occupancyPct;
    private Double grossChangePct;
    private List<RevenueSeriesPoint> byDay;
    private List<RevenueSeriesPoint> byWeek;
    private List<RevenueSeriesPoint> byRoomType;
    private List<RevenueTransactionDto> transactions;
}

