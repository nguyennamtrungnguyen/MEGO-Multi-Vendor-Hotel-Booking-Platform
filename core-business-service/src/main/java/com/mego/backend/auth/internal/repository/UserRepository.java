package com.mego.backend.auth.internal.repository;

import com.mego.backend.auth.internal.entity.User;
import com.mego.backend.auth.internal.domain.RoleName;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository cho {@link User}.
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    /** Tìm user theo email (dùng cho đăng nhập / kiểm tra trùng). */
    Optional<User> findByEmail(String email);

    /** Kiểm tra email đã tồn tại chưa (dùng khi đăng ký). */
    boolean existsByEmail(String email);

    /** Lấy danh sách user theo vai trò. */
    List<User> findByRole(RoleName role);

    /**
     * Ghi thời điểm đăng nhập bằng MỘT câu lệnh UPDATE, không đọc rồi ghi cả dòng. Nhiều người cùng đăng nhập vào một tài khoản
     * (vd cả nhóm thử dùng chung tài khoản mẫu) sẽ không đụng nhau: cách đọc-sửa-lưu cả thực thể bị MariaDB 11.6+ từ chối
     * (lỗi 1020 "Record has changed since last read") và trả HTTP 500.
     */
    @Modifying
    @Transactional
    @Query("update User u set u.lastLoginAt = :at where u.id = :id")
    int touchLastLogin(@Param("id") Long id, @Param("at") java.time.LocalDateTime at);
}
