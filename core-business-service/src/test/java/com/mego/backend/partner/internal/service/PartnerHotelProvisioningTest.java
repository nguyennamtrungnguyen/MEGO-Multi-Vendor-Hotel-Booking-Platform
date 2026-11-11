package com.mego.backend.partner.internal.service;

import com.mego.backend.hotel.internal.entity.Destination;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Dò điểm đến từ địa chỉ và tạo slug khi tạo khách sạn nháp cho đối tác (A1). */
class PartnerHotelProvisioningTest {

    private static Destination dest(String name, String province) {
        Destination d = new Destination();
        d.setName(name);
        d.setProvince(province);
        return d;
    }

    private final List<Destination> destinations = List.of(
            dest("Đà Nẵng", "Đà Nẵng"),
            dest("Phú Quốc", "Kiên Giang"),
            dest("Hồ Chí Minh", "TP. Hồ Chí Minh"),
            dest("Đà Lạt", "Lâm Đồng"));

    @Test
    void matchesDestinationByNameOrProvinceIgnoringAccents() {
        assertThat(PartnerHotelProvisioningService.matchDestination("12 Bạch Đằng, Hải Châu, Đà Nẵng", destinations).getName()).isEqualTo("Đà Nẵng");
        assertThat(PartnerHotelProvisioningService.matchDestination("Bai Khem, An Thoi, Kien Giang", destinations).getName()).isEqualTo("Phú Quốc");
        assertThat(PartnerHotelProvisioningService.matchDestination("88 Lê Lợi, Quận 1, TP. Hồ Chí Minh", destinations).getName()).isEqualTo("Hồ Chí Minh");
        assertThat(PartnerHotelProvisioningService.matchDestination("Hồ Tuyền Lâm, Lâm Đồng", destinations).getName()).isEqualTo("Đà Lạt");
    }

    @Test
    void doesNotMatchPartialWords() {
        // "Đà Lạt" không được khớp nhầm vào "Đà Nẵng" chỉ vì chung chữ "Đà"
        assertThat(PartnerHotelProvisioningService.matchDestination("Phường 4, Đà Lạt", destinations).getName()).isEqualTo("Đà Lạt");
    }

    @Test
    void fallsBackToFirstDestinationWhenNothingMatches() {
        assertThat(PartnerHotelProvisioningService.matchDestination("123 Đường ABC, Hà Giang", destinations).getName()).isEqualTo("Đà Nẵng");
        assertThat(PartnerHotelProvisioningService.matchDestination(null, destinations).getName()).isEqualTo("Đà Nẵng");
    }

    @Test
    void slugifiesVietnameseNames() {
        assertThat(PartnerHotelProvisioningService.slugify("Khách sạn Đà Nẵng Riverside!")).isEqualTo("khach-san-da-nang-riverside");
        assertThat(PartnerHotelProvisioningService.slugify("   ")).isEqualTo("khach-san");
    }
}
