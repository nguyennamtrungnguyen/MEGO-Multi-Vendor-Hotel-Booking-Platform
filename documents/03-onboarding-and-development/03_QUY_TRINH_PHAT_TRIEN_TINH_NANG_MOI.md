# QUY TRÌNH PHÁT TRIỂN TÍNH NĂNG MỚI (DEVELOPMENT WORKFLOW)

> **Tài liệu thuộc:** Thư mục `docs/03-onboarding-and-development`  
> **Áp dụng cho:** Kỹ sư Backend, Kỹ sư Frontend khi thêm module/tính năng vào MEGO

---

## 1. Chuẩn Quy ước Phân tầng (Layered Architecture Rules)

Khi bạn viết code thêm tính năng mới trong `ai-service` hoặc `tracking-service`, bạn **bắt buộc phải tuân theo cấu trúc phân tầng đã chuẩn hóa**:

```mermaid
graph TD
    Client["Client / API Gateway"] --> Controller["Tầng Controller: @RestController<br/>- Tiếp nhận HTTP request<br/>- Validate DTO (@Valid)<br/>- Gọi Service<br/>- Trả về ResponseEntity<DTO>"]
    Controller --> Service["Tầng Service: @Service<br/>- Xử lý Business Logic nghiệp vụ<br/>- Tính toán, kiểm tra quyền<br/>- Gọi Repository hoặc Client nội bộ"]
    Service --> Repo["Tầng Repository: @Repository<br/>- Thao tác trực tiếp với Database<br/>- JpaRepository, MongoRepository, JdbcTemplate"]
    Repo --> DB[(Database: PostgreSQL / MongoDB)]

    Controller -. "Sử dụng DTO" .-> DTO["Tầng DTO: Request / Response"]
    Service -. "Sử dụng DTO & Entity" .-> DTO
    Repo -. "Map dữ liệu" .-> Entity["Tầng Entity / Document"]
```

### 🚫 Những điều TUYỆT ĐỐI KHÔNG LÀM:
1. **Không gọi trực tiếp Repository từ Controller:** Mọi thao tác truy xuất dữ liệu bắt buộc phải đi qua Service.
2. **Không trả về Entity trực tiếp ra ngoài Controller:** Luôn chuyển đổi (map) Entity sang DTO tương ứng để bảo mật thông tin nhạy cảm (như mật khẩu, token, khóa bí mật).
3. **Không import chéo các package nội bộ:** Tầng Repository không được gọi ngược lại tầng Service hay Controller.

---

## 2. Quy trình 5 Bước Thêm một API Nghiệp vụ Mới

Ví dụ: Bạn muốn thêm tính năng **"Đánh dấu khách sạn yêu thích (Wishlist)"**:

### Bước 1: Thiết kế DTO (Data Transfer Object)
Tạo class trong package `dto/`:
```java
// WishlistRequestDto.java
package com.mego.ai.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class WishlistRequestDto {
    @NotNull(message = "Hotel ID không được để trống")
    private Long hotelId;
}
```

### Bước 2: Thiết kế Entity & Repository
* Tạo Entity trong package `entity/` (hoặc `document/` nếu dùng MongoDB).
* Tạo Interface Repository kế thừa `JpaRepository` trong `repository/`:
```java
package com.mego.ai.repository;

import com.mego.ai.entity.WishlistEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WishlistRepository extends JpaRepository<WishlistEntity, Long> {
    List<WishlistEntity> findByUserId(Long userId);
    boolean existsByUserIdAndHotelId(Long userId, Long hotelId);
}
```

### Bước 3: Viết Logic trong Tầng Service
Tạo Service trong `service/`:
```java
package com.mego.ai.service;

import com.mego.ai.dto.WishlistRequestDto;
import com.mego.ai.repository.WishlistRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class WishlistService {

    private final WishlistRepository wishlistRepository;

    @Transactional
    public void addToWishlist(Long userId, WishlistRequestDto request) {
        if (wishlistRepository.existsByUserIdAndHotelId(userId, request.getHotelId())) {
            return; // Đã thêm rồi, bỏ qua
        }
        // Lưu vào DB...
    }
}
```

### Bước 4: Viết Controller Tiếp nhận Request
Tạo Controller trong `controller/`:
```java
package com.mego.ai.controller;

import com.mego.ai.dto.WishlistRequestDto;
import com.mego.ai.service.WishlistService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/wishlists")
@RequiredArgsConstructor
public class WishlistController {

    private final WishlistService wishlistService;

    @PostMapping
    public ResponseEntity<Void> addWishlist(
            @RequestHeader(value = "X-User-Id", required = false) Long userId,
            @Valid @RequestBody WishlistRequestDto request) {
        if (userId == null) {
            return ResponseEntity.status(401).build();
        }
        wishlistService.addToWishlist(userId, request);
        return ResponseEntity.ok().build();
    }
}
```

### Bước 5: Cập nhật Định tuyến trong API Gateway (Nếu cần)
Nếu API mới thuộc một tiền tố mới chưa có trong `GatewayRoutesConfig.java`, hãy bổ sung route để Gateway chuyển tiếp tới đúng microservice.

---

## 3. Quy trình Phát sinh Sự kiện Liên Service (Outbox Event)

Nếu hành động của bạn cần thông báo cho các service khác (ví dụ: tạo khách sạn mới, đặt phòng mới):
1. Trong cùng một `@Transactional` của Service tại Core, lưu dữ liệu chính vào DB.
2. Đồng thời gọi `outboxService.saveEvent(aggregateType, aggregateId, eventType, payload)`.
3. Outbox Scheduler sẽ tự động đẩy sự kiện lên RabbitMQ `mego.events.exchange`.
4. Viết Consumer tại service nhận (như `ai-service` hoặc `tracking-service`) kèm logic kiểm tra `existsByEventId()` để đảm bảo tính Idempotent.

---

## 4. Kiểm thử Đóng gói Trước khi Commit Code

Trước khi tạo Pull Request hoặc bàn giao code, hãy luôn chạy 2 lệnh sau để đảm bảo không làm gãy bản build:

```powershell
# Chạy toàn bộ Unit & Integration Test
$env:MAVEN_OPTS = "-Xmx1024m -Xms256m -Xshare:off"
mvn clean test -f tracking-service/pom.xml
mvn clean test -f ai-service/pom.xml

# Kiểm tra đóng gói file Jar
mvn clean package -DskipTests -f tracking-service/pom.xml
mvn clean package -DskipTests -f ai-service/pom.xml
```

