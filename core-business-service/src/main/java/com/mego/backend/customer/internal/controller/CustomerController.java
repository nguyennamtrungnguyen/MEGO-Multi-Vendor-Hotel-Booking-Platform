package com.mego.backend.customer.internal.controller;

import com.mego.backend.customer.internal.dto.*;
import com.mego.backend.customer.internal.service.CustomerNotificationService;
import com.mego.backend.customer.internal.service.CustomerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/customer")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;
    private final CustomerNotificationService notificationService;

    @GetMapping("/data")
    public ResponseEntity<CustomerDataDto> getCustomerData() {
        return ResponseEntity.ok(customerService.getCustomerData());
    }

    @GetMapping("/profile")
    public ResponseEntity<CustomerProfileDto> getProfile() {
        return ResponseEntity.ok(customerService.getProfile());
    }

    @PutMapping("/profile")
    public ResponseEntity<CustomerProfileDto> updateProfile(@RequestBody CustomerProfileDto dto) {
        return ResponseEntity.ok(customerService.updateProfile(dto));
    }

    @PutMapping("/change-password")
    public ResponseEntity<Map<String, String>> changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        customerService.changePassword(req);
        return ResponseEntity.ok(Map.of("message", "Đổi mật khẩu thành công!"));
    }

    @GetMapping("/bookings")
    public ResponseEntity<List<CustomerBookingDto>> getBookings() {
        return ResponseEntity.ok(customerService.getBookings());
    }

    @GetMapping("/bookings/{idOrCode}")
    public ResponseEntity<CustomerBookingDto> getBooking(@PathVariable String idOrCode) {
        return ResponseEntity.ok(customerService.getBooking(idOrCode));
    }

    @PostMapping("/bookings/hold")
    public ResponseEntity<Map<String, Object>> holdRoomTemporarily(@RequestBody CheckoutInputDto input) {
        return ResponseEntity.ok(customerService.acquireTemporaryHold(input));
    }

    @PostMapping("/bookings")
    public ResponseEntity<CustomerBookingDto> createBooking(@RequestBody CheckoutInputDto input) {
        return ResponseEntity.ok(customerService.createBooking(input));
    }

    @PostMapping("/bookings/quote")
    public ResponseEntity<BookingQuoteDto> quoteBooking(@RequestBody CheckoutInputDto input) {
        return ResponseEntity.ok(customerService.quoteBooking(input));
    }

    /** Body tùy chọn {@code {reason}}. Đơn đã thanh toán chỉ tạo yêu cầu hủy chờ khách sạn xác nhận số tiền hoàn. */
    @PostMapping("/bookings/{idOrCode}/cancel")
    public ResponseEntity<CustomerBookingDto> cancelBooking(
            @PathVariable String idOrCode,
            @RequestBody(required = false) Map<String, String> body
    ) {
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(customerService.cancelBooking(idOrCode, reason));
    }

    /** Thêm / thay ảnh giao dịch sau khi đã gửi thanh toán. Body {@code {url}} (url từ POST /api/upload). */
    @PostMapping("/bookings/{idOrCode}/payment-proof")
    public ResponseEntity<CustomerBookingDto> addPaymentProof(
            @PathVariable String idOrCode,
            @RequestBody Map<String, String> body
    ) {
        return ResponseEntity.ok(customerService.addPaymentProof(idOrCode, body.get("url")));
    }

    @PostMapping("/bookings/{idOrCode}/confirm-payment")
    public ResponseEntity<CustomerBookingDto> confirmPayment(
            @PathVariable String idOrCode,
            @RequestBody Map<String, String> body
    ) {
        String method = body.getOrDefault("paymentMethod", "Thẻ ngân hàng");
        return ResponseEntity.ok(customerService.confirmPayment(idOrCode, method, body.get("proofUrl")));
    }

    @GetMapping("/wishlist")
    public ResponseEntity<List<WishlistDto>> getWishlist() {
        return ResponseEntity.ok(customerService.getWishlist());
    }

    @PostMapping("/wishlist")
    public ResponseEntity<WishlistDto> addWishlist(@RequestBody WishlistDto dto) {
        return ResponseEntity.ok(customerService.addWishlist(dto));
    }

    @DeleteMapping("/wishlist/{hotelId}")
    public ResponseEntity<Void> removeWishlist(@PathVariable String hotelId) {
        customerService.removeWishlist(hotelId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/payment-methods")
    public ResponseEntity<List<SavedPaymentMethodDto>> getPaymentMethods() {
        return ResponseEntity.ok(customerService.getPaymentMethods());
    }

    @PostMapping("/payment-methods")
    public ResponseEntity<SavedPaymentMethodDto> addPaymentMethod(@RequestBody SavedPaymentMethodDto dto) {
        return ResponseEntity.ok(customerService.addPaymentMethod(dto));
    }

    @PutMapping("/payment-methods/{id}/default")
    public ResponseEntity<Void> setDefaultPaymentMethod(@PathVariable Long id) {
        customerService.setDefaultPaymentMethod(id);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/payment-methods/{id}")
    public ResponseEntity<Void> removePaymentMethod(@PathVariable Long id) {
        customerService.removePaymentMethod(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/loyalty")
    public ResponseEntity<LoyaltyDto> getLoyalty() {
        return ResponseEntity.ok(customerService.getLoyalty());
    }

    @PostMapping("/loyalty/redeem")
    public ResponseEntity<Map<String, String>> redeemVoucher(@RequestBody Map<String, String> body) {
        String voucherId = body.get("voucherId");
        customerService.redeemVoucher(voucherId);
        return ResponseEntity.ok(Map.of("message", "Đổi voucher thành công!"));
    }

    @GetMapping("/pricing-config")
    public ResponseEntity<Map<String, Object>> getPricingConfig() {
        return ResponseEntity.ok(Map.of(
                "taxRate", 0.1,
                "serviceFeeRate", 0,
                "holdMinutes", 10
        ));
    }

    // ── Customer Reviews ───────────────────────────────────────────────────

    @PostMapping("/bookings/{idOrCode}/reviews")
    public ResponseEntity<PublicReviewDto> submitReview(
            @PathVariable String idOrCode,
            @RequestBody ReviewSubmitRequest request
    ) {
        return ResponseEntity.ok(customerService.submitReview(idOrCode, request));
    }

    @PostMapping("/reviews")
    public ResponseEntity<PublicReviewDto> submitReviewFromBody(
            @RequestBody ReviewSubmitRequest request
    ) {
        String idOrCode = request.getBookingId();
        return ResponseEntity.ok(customerService.submitReview(idOrCode, request));
    }

    // ── Customer Notifications ─────────────────────────────────────────────

    @GetMapping("/notifications")
    public ResponseEntity<List<CustomerNotificationDto>> getNotifications() {
        return ResponseEntity.ok(notificationService.getNotifications());
    }

    @PutMapping("/notifications/{id}/read")
    public ResponseEntity<Map<String, String>> markNotificationRead(@PathVariable Long id) {
        notificationService.markAsRead(id);
        return ResponseEntity.ok(Map.of("message", "Đã đánh dấu thông báo là đã đọc."));
    }

    @PutMapping("/notifications/read-all")
    public ResponseEntity<Map<String, String>> markAllNotificationsRead() {
        notificationService.markAllAsRead();
        return ResponseEntity.ok(Map.of("message", "Đã đánh dấu tất cả thông báo là đã đọc."));
    }
}

