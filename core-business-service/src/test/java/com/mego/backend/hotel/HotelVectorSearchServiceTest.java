package com.mego.backend.hotel;

import com.mego.backend.hotel.internal.domain.ApprovalStatus;
import com.mego.backend.hotel.internal.dto.HotelSummaryDto;
import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.repository.HotelEmbeddingDao;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.hotel.internal.service.EmbeddingService;
import com.mego.backend.hotel.internal.service.HotelEmbeddingService;
import com.mego.backend.hotel.internal.service.HotelGuestService;
import com.mego.backend.hotel.internal.service.HotelVectorSearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests - HotelVectorSearchService & RAG")
class HotelVectorSearchServiceTest {

    @Mock
    private HotelRepository hotelRepository;
    @Mock
    private HotelEmbeddingDao hotelEmbeddingDao;
    @Mock
    private HotelEmbeddingService hotelEmbeddingService;
    @Mock
    private EmbeddingService embeddingService;
    @Mock
    private HotelGuestService hotelGuestService;

    private HotelVectorSearchService searchService;

    @BeforeEach
    void setUp() {
        searchService = new HotelVectorSearchService(
                hotelRepository,
                hotelEmbeddingDao,
                hotelEmbeddingService,
                embeddingService,
                hotelGuestService
        );

        lenient().when(embeddingService.embedText(anyString()))
                .thenReturn(Collections.nCopies(768, 0.05));
    }

    @Test
    @DisplayName("1. Search by vector returns matched hotels ranked by MariaDB similarity score")
    void testSearchByVector() {
        Hotel h1 = Hotel.builder()
                .name("Grand Sunrise Boutique Hotel Da Nang")
                .starRating(4)
                .active(true)
                .approvalStatus(ApprovalStatus.APPROVED)
                .build();
        h1.setId(1L);

        HotelSummaryDto dto = HotelSummaryDto.builder()
                .id("1")
                .name(h1.getName())
                .stars(4)
                .build();

        when(hotelEmbeddingDao.searchSimilar(anyList(), anyInt(), anyDouble()))
                .thenReturn(List.of(
                        new HotelEmbeddingDao.VectorSearchResult(1L, "HOTEL_PROFILE", "Khách sạn view biển Đà Nẵng", 0.88),
                        new HotelEmbeddingDao.VectorSearchResult(1L, "HOTEL_POLICIES", "Hủy miễn phí trước 24 giờ", 0.75)
                ));

        when(hotelRepository.findAllByIdWithDetails(List.of(1L))).thenReturn(List.of(h1));
        when(hotelGuestService.mapToSummaryDto(h1)).thenReturn(dto);

        List<HotelSummaryDto> results = searchService.searchByVector("khách sạn view biển đà nẵng", 10, 0.05);

        assertNotNull(results);
        assertEquals(1, results.size());
        assertEquals("1", results.get(0).getId());
        assertNotNull(results.get(0).getMatchScore());
        assertTrue(results.get(0).getMatchScore() >= 70.0);
        assertNotNull(results.get(0).getMatchReason());
    }

    @Test
    @DisplayName("2. FindTopHotelIdsForQuery returns deduplicated hotel IDs for Chat RAG")
    void testFindTopHotelIdsForQuery() {
        when(hotelEmbeddingDao.searchSimilar(anyList(), anyInt(), anyDouble()))
                .thenReturn(List.of(
                        new HotelEmbeddingDao.VectorSearchResult(1L, "HOTEL_PROFILE", "Overview", 0.85),
                        new HotelEmbeddingDao.VectorSearchResult(1L, "HOTEL_POLICIES", "Policies", 0.80),
                        new HotelEmbeddingDao.VectorSearchResult(2L, "HOTEL_PROFILE", "Overview 2", 0.78)
                ));

        List<Long> hotelIds = searchService.findTopHotelIdsForQuery("resort đà nẵng", 5);

        assertEquals(2, hotelIds.size());
        assertEquals(List.of(1L, 2L), hotelIds);
    }

    @Test
    @DisplayName("3. Empty search query returns empty list without calling MariaDB")
    void testEmptyQueryReturnsEmptyList() {
        List<HotelSummaryDto> results = searchService.searchByVector("   ", 10, 0.05);
        assertTrue(results.isEmpty());
        verify(hotelEmbeddingDao, never()).searchSimilar(anyList(), anyInt(), anyDouble());
    }
}
