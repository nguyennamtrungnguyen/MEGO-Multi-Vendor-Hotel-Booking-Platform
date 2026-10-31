package com.mego.backend.hotel.internal.controller;

import com.mego.backend.hotel.internal.domain.AmenityScope;
import com.mego.backend.hotel.internal.entity.Amenity;
import com.mego.backend.hotel.internal.repository.AmenityRepository;
import com.mego.backend.partner.internal.dto.AmenityDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/amenities")
@RequiredArgsConstructor
public class AmenityPublicController {

    private final AmenityRepository amenityRepository;

    @GetMapping
    public ResponseEntity<List<AmenityDto>> getAmenities(@RequestParam(required = false) String scope) {
        List<Amenity> list;
        if (scope != null && !scope.isEmpty()) {
            try {
                AmenityScope s = AmenityScope.valueOf(scope.toUpperCase());
                list = amenityRepository.findByScope(s);
            } catch (Exception e) {
                list = amenityRepository.findAll();
            }
        } else {
            list = amenityRepository.findAll();
        }

        List<AmenityDto> dtos = list.stream().map(a -> AmenityDto.builder()
                .id(a.getId())
                .name(a.getName())
                .icon(a.getIcon())
                .scope(a.getScope() != null ? a.getScope().name() : "HOTEL")
                .category(a.getCategory())
                .build()
        ).collect(Collectors.toList());

        return ResponseEntity.ok(dtos);
    }
}

