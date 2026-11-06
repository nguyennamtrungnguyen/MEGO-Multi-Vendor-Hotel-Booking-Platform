package com.mego.backend.partner.internal.service;

import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.repository.UserRepository;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.entity.PartnerStaff;
import com.mego.backend.partner.internal.repository.PartnerProfileRepository;
import com.mego.backend.partner.internal.repository.PartnerStaffRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class PartnerAuthHelper {

    private final UserRepository userRepository;
    private final PartnerProfileRepository partnerProfileRepository;
    private final PartnerStaffRepository partnerStaffRepository;
    private final HotelRepository hotelRepository;

    public User getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName())) {
            if (auth.getDetails() instanceof Long userId) {
                Optional<User> byId = userRepository.findById(userId);
                if (byId.isPresent()) return byId.get();
            }
        }
        String email = (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getName()))
                ? auth.getName()
                : "partner@sunrise-danang.vn";

        return userRepository.findByEmail(email)
                .or(() -> userRepository.findByEmail("partner@mego.vn"))
                .or(() -> userRepository.findAll().stream().findFirst())
                .orElse(null);
    }

    public PartnerProfile getCurrentPartnerProfile() {
        User user = getCurrentUser();
        if (user != null) {
            Optional<PartnerProfile> profileOpt = partnerProfileRepository.findByUserId(user.getId());
            if (profileOpt.isPresent()) {
                return profileOpt.get();
            }

            // Check if user is partner staff
            Optional<PartnerStaff> staffOpt = partnerStaffRepository.findByUserId(user.getId());
            if (staffOpt.isPresent()) {
                return staffOpt.get().getPartnerProfile();
            }
        }

        // Fallback for dev / first profile
        return partnerProfileRepository.findAll().stream().findFirst()
                .orElseGet(() -> partnerProfileRepository.save(
                        PartnerProfile.builder()
                                .userId(user != null ? user.getId() : 1L)
                                .businessName("Grand Sunrise Boutique Hotel Da Nang")
                                .commissionRate(new java.math.BigDecimal("15.00"))
                                .build()
                ));
    }

    public List<Hotel> getPartnerHotels() {
        PartnerProfile profile = getCurrentPartnerProfile();
        if (profile == null) return List.of();
        List<Hotel> hotels = hotelRepository.findByPartnerProfileId(profile.getId());
        if (hotels.isEmpty()) {
            // In dev seeder, hotels 1, 2, 3 might be assigned to partnerProfileId 1 or 2
            hotels = hotelRepository.findAll();
        }
        return hotels;
    }

    public boolean ownsHotel(Long hotelId) {
        if (hotelId == null) return false;
        List<Hotel> hotels = getPartnerHotels();
        return hotels.stream().anyMatch(h -> h.getId().equals(hotelId));
    }
}

