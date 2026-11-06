package com.mego.backend.customer.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerDataDto {
    private CustomerProfileDto customer;
    private List<CustomerBookingDto> bookings;
    private List<WishlistDto> wishlist;
    private List<Map<String, Object>> promoCodes;
    private List<SavedPaymentMethodDto> savedPaymentMethods;
    private List<LoyaltyDto.RewardVoucherDto> vouchers;
    private List<LoyaltyDto.MyVoucherDto> myVouchers;
    private LoyaltyDto loyalty;
    private Map<String, String> bankTransferInfo;
    private Map<String, Object> pricingConfig;
}

