package com.mego.backend.hotel.internal.service;

import java.util.List;

/**
 * Interface cho dịch vụ tạo Vector nhúng (Text Embedding).
 * Chuyển đổi văn bản thành mảng vector số thực phục vụ tìm kiếm ngữ nghĩa và RAG.
 */
public interface EmbeddingService {

    /**
     * Tạo vector nhúng cho một đoạn văn bản.
     *
     * @param text Nội dung văn bản cần vector hóa
     * @return Danh sách các giá trị số thực đại diện cho vector
     */
    List<Double> embedText(String text);

    /**
     * Lấy số chiều vector của mô hình (ví dụ: 768 đối với text-embedding-004).
     */
    int getDimensions();

    /**
     * Tên mô hình tạo vector nhúng (ví dụ: "text-embedding-004").
     */
    String getModelName();

    /**
     * Kiểm tra tính hợp lệ về kích thước vector.
     */
    boolean validateDimensions(List<Double> vector);

    /**
     * Chuyển đổi vector danh sách Double sang chuỗi định dạng MariaDB Vector (vd: "[0.123, -0.456, ...]").
     */
    String formatVectorForMariaDb(List<Double> vector);
}

