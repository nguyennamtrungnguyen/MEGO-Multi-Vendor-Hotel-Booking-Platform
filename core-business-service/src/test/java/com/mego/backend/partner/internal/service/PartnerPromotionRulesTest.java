package com.mego.backend.partner.internal.service;

import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.partner.internal.dto.PromotionRequest;
import com.mego.backend.partner.internal.dto.RoomTypeRequest;
import com.mego.backend.promotion.internal.domain.VoucherType;
import com.mego.backend.promotion.internal.entity.PromotionVoucher;
import com.mego.backend.shared.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Quy tắc khuyến mãi, thống kê phần giảm do mã và kiểm hạng phòng (Đợt C). */
class PartnerPromotionRulesTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 11);

    private static PromotionRequest valid() {
        PromotionRequest r = new PromotionRequest();
        r.setName("  Giảm   cuối tuần ");
        r.setCode("weekend20");
        r.setType(VoucherType.PERCENT);
        r.setValue(new BigDecimal("20"));
        r.setMaxDiscount(new BigDecimal("500000"));
        r.setMinNights(1);
        r.setStartDate(TODAY.toString());
        r.setEndDate(TODAY.plusDays(30).toString());
        r.setWeekdays(List.of(6, 7, 6));
        r.setRoomTypeIds(List.of(5L));
        r.setUsageLimit(100);
        return r;
    }

    private static void check(Consumer<PromotionRequest> change, PromotionVoucher current, String message) {
        PromotionRequest r = valid();
        change.accept(r);
        assertThatThrownBy(() -> PartnerPromotionService.validate(PartnerPromotionService.normalize(r), current, TODAY, Set.of(5L), c -> false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining(message);
    }

    @Test
    void validRequestIsNormalized() {
        PartnerPromotionService.Normalized d = PartnerPromotionService.normalize(valid());
        assertThat(d.name()).isEqualTo("Giảm cuối tuần");
        assertThat(d.code()).isEqualTo("WEEKEND20");
        assertThat(d.weekdays()).containsExactly(6, 7);
        assertThatCode(() -> PartnerPromotionService.validate(d, null, TODAY, Set.of(5L), c -> false)).doesNotThrowAnyException();
    }

    @Test
    void rejectsInvalidPromotions() {
        check(r -> r.setCode("ab"), null, "4–20");
        check(r -> r.setCode("MEGO2026"), null, "MEGO");
        check(r -> r.setValue(new BigDecimal("95")), null, "1 đến 90");
        check(r -> { r.setType(VoucherType.FIXED_AMOUNT); r.setValue(new BigDecimal("5000")); r.setMaxDiscount(null); }, null, "10.000");
        check(r -> { r.setType(VoucherType.FIXED_AMOUNT); r.setValue(new BigDecimal("100000")); }, null, "Giảm tối đa");
        check(r -> { r.setType(VoucherType.FIXED_AMOUNT); r.setValue(new BigDecimal("100000")); r.setMaxDiscount(null);
            r.setMinOrderAmount(new BigDecimal("100000")); }, null, "Đơn tối thiểu");
        check(r -> r.setMinNights(0), null, "1 đến 30");
        check(r -> r.setEndDate(TODAY.minusDays(1).toString()), null, "Ngày kết thúc");
        check(r -> r.setEndDate(TODAY.plusDays(400).toString()), null, "366");
        check(r -> r.setWeekdays(List.of()), null, "ít nhất một thứ");
        check(r -> r.setRoomTypeIds(List.of(99L)), null, "không thuộc khách sạn");
        check(r -> r.setStartDate("11/11/2026"), null, "không hợp lệ");
    }

    @Test
    void usedPromotionKeepsCodeAndLimit() {
        PromotionVoucher used = new PromotionVoucher();
        used.setCode("WEEKEND20");
        used.setUsedCount(12);
        check(r -> r.setCode("OTHER2026"), used, "không thể đổi");
        check(r -> r.setUsageLimit(10), used, "(12)");
        assertThatThrownBy(() -> PartnerPromotionService.validate(PartnerPromotionService.normalize(valid()), null, TODAY, Set.of(5L), c -> true))
                .hasMessageContaining("đã tồn tại");
    }

    @Test
    void discountGivenCountsOnlyTheHotelCodePart() {
        PromotionVoucher percent = new PromotionVoucher();
        percent.setType(VoucherType.PERCENT);
        percent.setValue(new BigDecimal("20"));
        percent.setMaxDiscount(new BigDecimal("300000"));
        Booking b = Booking.builder().pricePerNight(new BigDecimal("1000000")).numberOfNights(2).numberOfRooms(1)
                .discount(new BigDecimal("450000")).build();
        // 20% × 2.000.000 = 400.000, trần 300.000; đơn giảm 450.000 (gồm ưu đãi hạng thành viên) → tính 300.000
        assertThat(PartnerPromotionService.discountByCode(b, percent)).isEqualByComparingTo("300000");

        PromotionVoucher fixed = new PromotionVoucher();
        fixed.setType(VoucherType.FIXED_AMOUNT);
        fixed.setValue(new BigDecimal("200000"));
        b.setDiscount(new BigDecimal("150000"));
        assertThat(PartnerPromotionService.discountByCode(b, fixed)).isEqualByComparingTo("150000");
    }

    @Test
    void roomTypeValidation() {
        RoomTypeRequest r = new RoomTypeRequest();
        r.setName("Deluxe");
        r.setTotalRooms(10);
        r.setBasePrice(new BigDecimal("900000"));
        r.setMaxAdults(2);
        assertThatCode(() -> PartnerRoomService.validateRoomType(r)).doesNotThrowAnyException();
        r.setTotalRooms(0);
        assertThatThrownBy(() -> PartnerRoomService.validateRoomType(r)).hasMessageContaining("Số phòng");
        r.setTotalRooms(10);
        r.setBasePrice(new BigDecimal("1000"));
        assertThatThrownBy(() -> PartnerRoomService.validateRoomType(r)).hasMessageContaining("50.000");
    }
}
