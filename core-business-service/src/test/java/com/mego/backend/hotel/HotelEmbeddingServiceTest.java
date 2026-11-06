package com.mego.backend.hotel;

import com.mego.backend.hotel.internal.domain.ApprovalStatus;
import com.mego.backend.hotel.internal.entity.*;
import com.mego.backend.hotel.internal.repository.HotelEmbeddingDao;
import com.mego.backend.hotel.internal.repository.HotelPolicyRepository;
import com.mego.backend.hotel.internal.repository.HotelRepository;
import com.mego.backend.hotel.internal.service.EmbeddingService;
import com.mego.backend.hotel.internal.service.GeminiEmbeddingService;
import com.mego.backend.hotel.internal.service.HotelEmbeddingService;
import com.mego.backend.inventory.internal.entity.RoomType;
import com.mego.backend.inventory.internal.repository.RoomTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests - HotelEmbeddingService & Document Chunking")
class HotelEmbeddingServiceTest {

    @Mock
    private HotelRepository hotelRepository;
    @Mock
    private HotelPolicyRepository policyRepository;
    @Mock
    private RoomTypeRepository roomTypeRepository;
    @Mock
    private EmbeddingService embeddingService;
    @Mock
    private HotelEmbeddingDao hotelEmbeddingDao;

    private HotelEmbeddingService hotelEmbeddingService;

    @BeforeEach
    void setUp() {
        hotelEmbeddingService = new HotelEmbeddingService(
                hotelRepository,
                policyRepository,
                roomTypeRepository,
                embeddingService,
                hotelEmbeddingDao
        );

        lenient().when(embeddingService.getModelName()).thenReturn("text-embedding-004");
        lenient().when(embeddingService.getDimensions()).thenReturn(768);
        lenient().when(embeddingService.validateDimensions(anyList())).thenReturn(true);
        lenient().when(embeddingService.embedText(anyString()))
                .thenReturn(Collections.nCopies(768, 0.05));
    }

    @Test
    @DisplayName("1. Index single hotel creates chunks and upserts to MariaDB")
    void testIndexSingleHotel() {
        Hotel hotel = Hotel.builder()
                .name("InterContinental Danang")
                .starRating(5)
                .active(true)
                .approvalStatus(ApprovalStatus.APPROVED)
                .description("Khu nghỉ dưỡng 5 sao bán đảo Sơn Trà")
                .build();
        hotel.setId(10L);

        HotelPolicy policy = HotelPolicy.builder()
                .hotel(hotel)
                .freeCancelBeforeHours(24)
                .petPolicy("Cho phép thú cưng dưới 10kg")
                .build();

        RoomType room = RoomType.builder()
                .hotelId(10L)
                .name("Deluxe Ocean View")
                .active(true)
                .maxAdults(2)
                .maxChildren(1)
                .bedType("King Bed")
                .build();

        when(hotelRepository.findByIdWithDetails(10L)).thenReturn(Optional.of(hotel));
        when(policyRepository.findByHotelId(10L)).thenReturn(Optional.of(policy));
        when(roomTypeRepository.findByHotelId(10L)).thenReturn(List.of(room));
        when(hotelEmbeddingDao.findContentHash(eq(10L), anyString())).thenReturn(Optional.empty());

        hotelEmbeddingService.indexSingleHotel(10L);

        // Phải gọi upsert ít nhất cho PROFILE, POLICIES, ROOM_CATALOG
        verify(hotelEmbeddingDao, atLeast(2)).upsertEmbedding(
                eq(10L), anyString(), anyString(), anyList(), eq("text-embedding-004"), eq(768), anyString()
        );
    }

    @Test
    @DisplayName("2. Unchanged content hash skips redundant embedding generation (Cost Optimization)")
    void testContentHashAvoidsRedundantEmbeddings() {
        Hotel hotel = Hotel.builder()
                .name("Furama Resort Danang")
                .starRating(5)
                .active(true)
                .approvalStatus(ApprovalStatus.APPROVED)
                .description("Resort nghỉ dưỡng biển")
                .build();
        hotel.setId(20L);

        when(hotelRepository.findByIdWithDetails(20L)).thenReturn(Optional.of(hotel));
        when(policyRepository.findByHotelId(20L)).thenReturn(Optional.empty());
        when(roomTypeRepository.findByHotelId(20L)).thenReturn(List.of());

        // Giả lập hash đã tồn tại trong CSDL và trùng khớp
        when(hotelEmbeddingDao.findContentHash(eq(20L), eq(HotelEmbeddingService.DOC_TYPE_PROFILE)))
                .thenAnswer(inv -> Optional.of(GeminiEmbeddingService.computeSha256("Khách sạn: Furama Resort Danang. Tiêu chuẩn: 5 sao. Giới thiệu: Resort nghỉ dưỡng biển")));

        hotelEmbeddingService.indexSingleHotel(20L);

        // Không được gọi embeddingService vì nội dung không hề thay đổi!
        verify(embeddingService, never()).embedText(anyString());
    }

    @Test
    @DisplayName("3. Inactive or unapproved hotel triggers deletion of existing embeddings")
    void testInactiveHotelDeletesEmbeddings() {
        Hotel inactiveHotel = Hotel.builder()
                .name("Khách sạn chưa duyệt")
                .active(false)
                .approvalStatus(ApprovalStatus.PENDING)
                .build();
        inactiveHotel.setId(30L);

        when(hotelRepository.findByIdWithDetails(30L)).thenReturn(Optional.of(inactiveHotel));

        hotelEmbeddingService.indexSingleHotel(30L);

        verify(hotelEmbeddingDao, times(1)).deleteByHotelId(30L);
        verify(hotelEmbeddingDao, never()).upsertEmbedding(anyLong(), any(), any(), any(), any(), anyInt(), any());
    }

    @Test
    @DisplayName("4. HotelChangedEvent DELETED removes embeddings from MariaDB")
    void testHandleHotelChangedEventDeleted() {
        HotelChangedEvent event = new HotelChangedEvent(99L, HotelChangedEvent.ChangeType.DELETED);

        hotelEmbeddingService.handleHotelChanged(event);

        verify(hotelEmbeddingDao, times(1)).deleteByHotelId(99L);
    }
}
