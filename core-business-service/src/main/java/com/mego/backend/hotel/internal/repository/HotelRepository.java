package com.mego.backend.hotel.internal.repository;

import com.mego.backend.hotel.internal.entity.Hotel;
import com.mego.backend.hotel.internal.domain.ApprovalStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository cho {@link Hotel}.
 *
 * <p>Extends {@link JpaSpecificationExecutor} để hỗ trợ tìm kiếm động
 * (theo destination, khoảng giá, số sao, tiện nghi...) kết hợp phân trang.</p>
 *
 * <p>Tìm kiếm phức tạp (multi-filter) sẽ được xây dựng bằng {@code Specification<Hotel>}
 * ở tầng Service, không cần viết query cứng ở đây.</p>
 */
@Repository
public interface HotelRepository extends JpaRepository<Hotel, Long>,
        JpaSpecificationExecutor<Hotel> {

    /** Tìm khách sạn theo slug (cho trang chi tiết SEO-friendly). */
    Optional<Hotel> findBySlug(String slug);

    /** Kiểm tra slug đã tồn tại chưa. */
    boolean existsBySlug(String slug);


    // Page<Hotel> findByPartnerProfileIdAndActiveTrue(String name, Pageable pageable);

    /**
     * Lấy danh sách khách sạn của một đối tác (phân trang).
     * Dùng cho dashboard partner.
     */
    Page<Hotel> findByPartnerProfileId(Long partnerProfileId, Pageable pageable);

    /**
     * Lấy toàn bộ danh sách khách sạn của một đối tác.
     */
    java.util.List<Hotel> findByPartnerProfileId(Long partnerProfileId);

    /**
     * Lấy danh sách khách sạn theo trạng thái duyệt (phân trang).
     * Dùng cho trang quản trị admin.
     */
    Page<Hotel> findByApprovalStatus(ApprovalStatus approvalStatus, Pageable pageable);

    /**
     * Lấy danh sách khách sạn đang hoạt động của một đối tác.
     * Dùng khi đối tác tạo voucher/payout.
     */
    Page<Hotel> findByPartnerProfileIdAndActiveTrue(Long partnerProfileId, Pageable pageable);

    /**
     * Lấy danh sách khách sạn kèm destination và amenities để đánh chỉ mục vector.
     */
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"destination", "amenities"})
    @org.springframework.data.jpa.repository.Query("SELECT h FROM Hotel h WHERE h.active = true AND h.approvalStatus = :status")
    java.util.List<Hotel> findAllActiveByStatusWithDetails(@org.springframework.data.repository.query.Param("status") ApprovalStatus status);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"destination", "amenities"})
    @org.springframework.data.jpa.repository.Query("SELECT h FROM Hotel h WHERE h.id IN :ids")
    java.util.List<Hotel> findAllByIdWithDetails(@org.springframework.data.repository.query.Param("ids") java.util.Collection<Long> ids);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"destination", "amenities"})
    @org.springframework.data.jpa.repository.Query("SELECT h FROM Hotel h WHERE h.id = :id")
    Optional<Hotel> findByIdWithDetails(@org.springframework.data.repository.query.Param("id") Long id);
}
