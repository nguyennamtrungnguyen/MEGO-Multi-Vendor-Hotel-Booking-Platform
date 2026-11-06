package com.mego.backend.hotel;

import java.util.List;

/**
 * Public API của module Hotel cho tìm kiếm ngữ nghĩa thông minh bằng MariaDB Vector.
 * Phục vụ cho tính năng RAG của Chat Assistant và các module khác mà không vi phạm ranh giới Module.
 */
public interface HotelVectorSearchApi {

    /**
     * Tìm kiếm danh sách ID khách sạn phù hợp nhất với câu truy vấn ngữ nghĩa tự nhiên.
     *
     * @param query Câu hỏi hoặc yêu cầu tự nhiên của người dùng
     * @param limit Số lượng khách sạn tối đa muốn lấy
     * @return Danh sách ID khách sạn phù hợp nhất từ MariaDB Vector
     */
    List<Long> findTopHotelIdsForQuery(String query, int limit);
}

