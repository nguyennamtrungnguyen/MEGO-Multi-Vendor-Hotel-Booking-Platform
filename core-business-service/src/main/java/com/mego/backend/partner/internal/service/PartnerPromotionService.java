package com.mego.backend.partner.internal.service;

import com.mego.backend.booking.internal.domain.BookingStatus;
import com.mego.backend.booking.internal.entity.Booking;
import com.mego.backend.booking.internal.repository.BookingRepository;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import com.mego.backend.partner.internal.domain.PartnerPermission;
import com.mego.backend.partner.internal.dto.*;
import com.mego.backend.promotion.internal.domain.VoucherScope;
import com.mego.backend.promotion.internal.domain.VoucherType;
import com.mego.backend.promotion.internal.entity.PromotionVoucher;
import com.mego.backend.promotion.internal.repository.PromotionVoucherRepository;
import com.mego.backend.shared.exception.BadRequestException;
import com.mego.backend.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Khuyến mãi của khách sạn. Quy tắc kiểm tra giống mock frontend ({@code partnerPromotionApi.ts}),
 * thống kê 30 ngày tính từ đơn có dùng mã của khách sạn.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerPromotionService {

    static final Pattern CODE_PATTERN = Pattern.compile("^[A-Z0-9]{4,20}$");
    static final int STATS_WINDOW_DAYS = 30;
    private static final BigDecimal MIN_FIXED = new BigDecimal("10000");
    private static final BigDecimal MAX_FIXED = new BigDecimal("50000000");

    private final PromotionVoucherRepository promotionVoucherRepository;
    private final BookingRepository bookingRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final PartnerAuthHelper authHelper;

    /** Mã khuyến mãi thuộc khách sạn của đối tác; mã của sàn (PLATFORM) không sửa được ở đây → 404. */
    private PromotionVoucher ownedVoucher(Long id) {
        PromotionVoucher v = promotionVoucherRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy chương trình khuyến mãi."));
        authHelper.assertOwnsHotel(v.getHotelId());
        return v;
    }

    @Transactional(readOnly = true)
    public List<PromotionDto> listPromotions(Long hotelId) {
        authHelper.requirePermission(PartnerPermission.PROMOTION_MANAGE);
        authHelper.assertOwnsHotel(hotelId);
        List<PromotionVoucher> list = promotionVoucherRepository.findByHotelIdOrderByCreatedAtDesc(hotelId);
        return list.stream().map(this::toDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PromotionStatsDto getPromotionStats(Long hotelId) {
        authHelper.requirePermission(PartnerPermission.PROMOTION_MANAGE);
        Hotel hotel = authHelper.requireOwnedHotel(hotelId);
        List<PromotionVoucher> list = promotionVoucherRepository.findByHotelIdOrderByCreatedAtDesc(hotelId);
        LocalDate today = LocalDate.now();
        Map<String, PromotionVoucher> byCode = new HashMap<>();
        list.forEach(v -> byCode.put(v.getCode().toUpperCase(Locale.ROOT), v));

        LocalDateTime since = today.minusDays(STATS_WINDOW_DAYS).atStartOfDay();
        List<Booking> bookings = bookingRepository.findByHotelIdInOrderByCreatedAtDesc(PartnerAuthHelper.bookingHotelKeys(hotel)).stream()
                .filter(b -> b.getVoucherCode() != null && byCode.containsKey(b.getVoucherCode().trim().toUpperCase(Locale.ROOT)))
                .filter(b -> b.getStatus() != BookingStatus.CANCELLED)
                .filter(b -> b.getCreatedAt() != null && !b.getCreatedAt().isBefore(since))
                .toList();

        BigDecimal discountGiven = BigDecimal.ZERO;
        for (Booking b : bookings) {
            discountGiven = discountGiven.add(discountByCode(b, byCode.get(b.getVoucherCode().trim().toUpperCase(Locale.ROOT))));
        }

        return PromotionStatsDto.builder()
                .total(list.size())
                .running((int) list.stream().filter(v -> "RUNNING".equals(calculateStatus(v, today))).count())
                .totalRedemptions(list.stream().mapToInt(PromotionVoucher::getUsedCount).sum())
                .bookingsWithCode(bookings.size())
                .revenueWithCode(bookings.stream().map(Booking::getTotal).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add))
                .discountGiven(discountGiven)
                .build();
    }

    /** Phần giảm do mã của khách sạn (không gồm ưu đãi hạng thành viên của MeGo): min(theo quy tắc mã, giảm thực tế của đơn). */
    static BigDecimal discountByCode(Booking b, PromotionVoucher v) {
        if (v == null) return BigDecimal.ZERO;
        BigDecimal byRule;
        if (v.getType() == VoucherType.PERCENT) {
            BigDecimal roomAmount = Optional.ofNullable(b.getPricePerNight()).orElse(BigDecimal.ZERO)
                    .multiply(BigDecimal.valueOf(Math.max(1, b.getNumberOfNights())))
                    .multiply(BigDecimal.valueOf(Math.max(1, b.getNumberOfRooms())));
            byRule = roomAmount.multiply(v.getValue()).divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP);
            if (v.getMaxDiscount() != null) byRule = byRule.min(v.getMaxDiscount());
        } else {
            byRule = Optional.ofNullable(v.getValue()).orElse(BigDecimal.ZERO);
        }
        BigDecimal actual = Optional.ofNullable(b.getDiscount()).orElse(BigDecimal.ZERO);
        return byRule.min(actual).max(BigDecimal.ZERO);
    }

    @Transactional
    public PromotionDto createPromotion(Long hotelId, PromotionRequest req) {
        authHelper.requirePermission(PartnerPermission.PROMOTION_MANAGE);
        authHelper.assertOwnsHotel(hotelId);
        Normalized data = normalize(req);
        validate(data, null, LocalDate.now(), ownRoomTypeIds(hotelId), code -> promotionVoucherRepository.existsByHotelIdAndCode(hotelId, code));

        PromotionVoucher v = PromotionVoucher.builder()
                .hotelId(hotelId)
                .scope(VoucherScope.PARTNER)
                .usedCount(0)
                .active(true)
                .build();
        apply(v, data);
        return toDto(promotionVoucherRepository.save(v));
    }

    @Transactional
    public PromotionDto updatePromotion(Long id, PromotionRequest req) {
        authHelper.requirePermission(PartnerPermission.PROMOTION_MANAGE);
        PromotionVoucher v = ownedVoucher(id);
        LocalDate today = LocalDate.now();
        if (v.getEndDate() != null && v.getEndDate().isBefore(today)) {
            throw new BadRequestException("Chương trình đã kết thúc, không thể sửa.");
        }
        Normalized data = normalize(req);
        validate(data, v, today, ownRoomTypeIds(v.getHotelId()),
                code -> !code.equalsIgnoreCase(v.getCode()) && promotionVoucherRepository.existsByHotelIdAndCode(v.getHotelId(), code));
        apply(v, data);
        return toDto(promotionVoucherRepository.save(v));
    }

    @Transactional
    public PromotionDto setPromotionActive(Long id, boolean active) {
        authHelper.requirePermission(PartnerPermission.PROMOTION_MANAGE);
        PromotionVoucher v = ownedVoucher(id);
        if (v.getEndDate() != null && v.getEndDate().isBefore(LocalDate.now())) {
            throw new BadRequestException("Chương trình đã kết thúc.");
        }
        v.setActive(active);
        promotionVoucherRepository.save(v);
        return toDto(v);
    }

    @Transactional
    public void deletePromotion(Long id) {
        authHelper.requirePermission(PartnerPermission.PROMOTION_MANAGE);
        PromotionVoucher v = ownedVoucher(id);
        if (v.getUsedCount() > 0) {
            throw new BadRequestException("Mã đã có khách sử dụng nên không xóa được, hãy tạm dừng chương trình.");
        }
        promotionVoucherRepository.delete(v);
    }

    // ── Kiểm tra dữ liệu ──────────────────────────────────────────────────────

    /** Dữ liệu đã chuẩn hóa từ request (cắt khoảng trắng, mã in hoa, bỏ trùng thứ / hạng phòng). */
    record Normalized(String name, String code, VoucherType type, BigDecimal value, BigDecimal maxDiscount, int minNights,
                      BigDecimal minOrderAmount, LocalDate startDate, LocalDate endDate, List<Integer> weekdays,
                      List<Long> roomTypeIds, Integer usageLimit) {
    }

    static Normalized normalize(PromotionRequest req) {
        if (req == null) throw new BadRequestException("Thiếu dữ liệu khuyến mãi.");
        String name = req.getName() == null ? "" : req.getName().trim().replaceAll("\\s+", " ");
        String code = req.getCode() == null ? "" : req.getCode().trim().toUpperCase(Locale.ROOT);
        List<Integer> weekdays = req.getWeekdays() == null ? List.of() : req.getWeekdays().stream().filter(Objects::nonNull).distinct().sorted().toList();
        List<Long> roomTypeIds = req.getRoomTypeIds() == null ? List.of() : req.getRoomTypeIds().stream().filter(Objects::nonNull).distinct().sorted().toList();
        return new Normalized(name, code, req.getType(), req.getValue(), req.getMaxDiscount(), req.getMinNights(),
                req.getMinOrderAmount(), parseDate(req.getStartDate(), "bắt đầu"), parseDate(req.getEndDate(), "kết thúc"),
                weekdays, roomTypeIds, req.getUsageLimit());
    }

    /**
     * Quy tắc như form frontend. {@code current} = mã đang sửa (null khi tạo mới);
     * {@code codeTaken} trả true nếu mã đã có ở khách sạn (không tính chính nó).
     */
    static void validate(Normalized d, PromotionVoucher current, LocalDate today, Set<Long> ownRoomTypeIds,
                         java.util.function.Predicate<String> codeTaken) {
        if (d.name().length() < 3 || d.name().length() > 60) throw new BadRequestException("Tên chương trình từ 3 đến 60 ký tự.");
        if (!CODE_PATTERN.matcher(d.code()).matches()) throw new BadRequestException("Mã gồm 4–20 chữ in hoa hoặc số, không dấu, không khoảng trắng.");
        if (d.code().startsWith("MEGO")) throw new BadRequestException("Tiền tố MEGO dành cho mã của sàn.");
        int used = current != null ? current.getUsedCount() : 0;
        if (current != null && used > 0 && !current.getCode().equalsIgnoreCase(d.code())) {
            throw new BadRequestException("Mã đã có khách sử dụng, không thể đổi.");
        }
        if (codeTaken.test(d.code())) throw new BadRequestException("Mã " + d.code() + " đã tồn tại ở khách sạn này.");
        if (d.type() == null) throw new BadRequestException("Vui lòng chọn loại giảm giá.");
        BigDecimal value = d.value();
        if (d.type() == VoucherType.PERCENT) {
            if (!isInteger(value) || value.compareTo(BigDecimal.ONE) < 0 || value.compareTo(new BigDecimal("90")) > 0) {
                throw new BadRequestException("Phần trăm giảm từ 1 đến 90.");
            }
        } else if (!isInteger(value) || value.compareTo(MIN_FIXED) < 0 || value.compareTo(MAX_FIXED) > 0) {
            throw new BadRequestException("Số tiền giảm từ 10.000 ₫ đến 50.000.000 ₫.");
        }
        if (d.maxDiscount() != null && (d.type() != VoucherType.PERCENT || d.maxDiscount().compareTo(MIN_FIXED) < 0)) {
            throw new BadRequestException("Giảm tối đa chỉ áp dụng cho giảm theo %, tối thiểu 10.000 ₫.");
        }
        if (d.minOrderAmount() != null && d.minOrderAmount().signum() < 0) throw new BadRequestException("Giá trị đơn tối thiểu không âm.");
        if (d.type() == VoucherType.FIXED_AMOUNT && d.minOrderAmount() != null && d.minOrderAmount().compareTo(value) <= 0) {
            throw new BadRequestException("Đơn tối thiểu phải lớn hơn số tiền giảm.");
        }
        if (d.minNights() < 1 || d.minNights() > 30) throw new BadRequestException("Số đêm tối thiểu từ 1 đến 30.");
        if (d.startDate().isAfter(d.endDate())) throw new BadRequestException("Ngày kết thúc phải sau ngày bắt đầu.");
        if (d.endDate().isBefore(today)) throw new BadRequestException("Ngày kết thúc không được ở quá khứ.");
        if (ChronoUnit.DAYS.between(d.startDate(), d.endDate()) + 1 > 366) throw new BadRequestException("Thời gian hiệu lực tối đa 366 ngày.");
        if (d.weekdays().isEmpty()) throw new BadRequestException("Chọn ít nhất một thứ áp dụng.");
        if (d.weekdays().stream().anyMatch(w -> w < 1 || w > 7)) throw new BadRequestException("Thứ áp dụng phải từ 1 (Thứ Hai) đến 7 (Chủ nhật).");
        if (d.roomTypeIds().stream().anyMatch(id -> !ownRoomTypeIds.contains(id))) throw new BadRequestException("Hạng phòng không thuộc khách sạn.");
        if (d.usageLimit() != null && d.usageLimit() < Math.max(1, used)) {
            throw new BadRequestException(used > 0 ? "Giới hạn không nhỏ hơn số lượt đã dùng (" + used + ")." : "Giới hạn lượt dùng tối thiểu 1.");
        }
    }

    private static void apply(PromotionVoucher v, Normalized d) {
        v.setName(d.name());
        v.setCode(d.code());
        v.setType(d.type());
        v.setValue(d.value());
        v.setMaxDiscount(d.maxDiscount());
        v.setMinNights(d.minNights());
        v.setMinOrderAmount(d.minOrderAmount());
        v.setStartDate(d.startDate());
        v.setEndDate(d.endDate());
        v.setWeekdays(new ArrayList<>(d.weekdays()));
        v.setRoomTypeIds(new ArrayList<>(d.roomTypeIds()));
        v.setUsageLimit(d.usageLimit());
    }

    private Set<Long> ownRoomTypeIds(Long hotelId) {
        return roomTypeRepository.findByHotelId(hotelId).stream().map(RoomType::getId).collect(Collectors.toSet());
    }

    private static boolean isInteger(BigDecimal v) {
        return v != null && v.stripTrailingZeros().scale() <= 0;
    }

    private static LocalDate parseDate(String value, String label) {
        if (value == null || value.isBlank()) throw new BadRequestException("Vui lòng chọn ngày " + label + ".");
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new BadRequestException("Ngày " + label + " không hợp lệ (yyyy-MM-dd).");
        }
    }

    static String calculateStatus(PromotionVoucher v, LocalDate today) {
        if (v.getEndDate().isBefore(today)) return "EXPIRED";
        if (v.getUsageLimit() != null && v.getUsedCount() >= v.getUsageLimit()) return "EXHAUSTED";
        if (!v.isActive()) return "PAUSED";
        if (v.getStartDate().isAfter(today)) return "SCHEDULED";
        return "RUNNING";
    }

    private PromotionDto toDto(PromotionVoucher v) {
        return PromotionDto.builder()
                .id(v.getId())
                .hotelId(v.getHotelId())
                .scope(v.getScope())
                .name(v.getName())
                .code(v.getCode())
                .type(v.getType())
                .value(v.getValue())
                .maxDiscount(v.getMaxDiscount())
                .minNights(v.getMinNights())
                .minOrderAmount(v.getMinOrderAmount())
                .roomTypeIds(v.getRoomTypeIds() != null ? new ArrayList<>(v.getRoomTypeIds()) : List.of())
                .startDate(v.getStartDate().toString())
                .endDate(v.getEndDate().toString())
                .weekdays(v.getWeekdays() != null ? new ArrayList<>(v.getWeekdays()) : List.of())
                .usageLimit(v.getUsageLimit())
                .usedCount(v.getUsedCount())
                .active(v.isActive())
                .createdAt(v.getCreatedAt() != null ? v.getCreatedAt().toString() : LocalDateTime.now().toString())
                .status(calculateStatus(v, LocalDate.now()))
                .build();
    }
}
