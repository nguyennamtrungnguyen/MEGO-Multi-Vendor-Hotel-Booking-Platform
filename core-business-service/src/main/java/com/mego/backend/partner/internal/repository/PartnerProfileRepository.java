package com.mego.backend.partner.internal.repository;

import com.mego.backend.partner.internal.entity.PartnerProfile;
import com.mego.backend.partner.internal.domain.PartnerApprovalStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository cho {@link PartnerProfile}.
 */
@Repository
public interface PartnerProfileRepository extends JpaRepository<PartnerProfile, Long> {

    /** Tìm hồ sơ đối tác theo userId (quan hệ 1-1). */
    Optional<PartnerProfile> findByUserId(Long userId);

    /** Khóa hồ sơ đối tác khi tạo lệnh rút tiền: hai lệnh song song của cùng đối tác chạy lần lượt, không rút vượt số dư. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT p FROM PartnerProfile p WHERE p.id = :id")
    Optional<PartnerProfile> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Long id);

    /** Kiểm tra user đã có hồ sơ đối tác chưa. */
    boolean existsByUserId(Long userId);

    /** Lấy danh sách đối tác theo trạng thái duyệt (phân trang – dùng cho admin). */
    Page<PartnerProfile> findByApprovalStatus(PartnerApprovalStatus approvalStatus, Pageable pageable);
}
