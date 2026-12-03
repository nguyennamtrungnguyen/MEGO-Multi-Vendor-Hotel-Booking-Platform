package com.mego.backend.shared.service;

import com.mego.backend.shared.dto.UploadResponseDto;
import com.mego.backend.shared.exception.BadRequestException;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.*;

/**
 * Dịch vụ lưu trữ tập tin tải lên (ảnh khách sạn, hạng phòng, biên lai chuyển khoản, giấy tờ pháp lý) vào thư mục cục bộ.
 */
@Service
@Slf4j
public class FileStorageService {

    @Value("${mego.upload.dir:./uploads}")
    private String uploadDir;

    private Path rootLocation;

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "webp", "gif", "svg", "pdf"
    );

    /**
     * Khởi tạo và tự động tạo thư mục gốc lưu trữ file upload ngay khi ứng dụng khởi chạy.
     */
    @PostConstruct
    public void init() {
        this.rootLocation = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.rootLocation);
            log.info("[FileStorageService] Upload directory initialized at: {}", this.rootLocation);
        } catch (IOException e) {
            log.error("[FileStorageService] Could not initialize storage directory", e);
            throw new RuntimeException("Could not initialize storage directory", e);
        }
    }

    /**
     * Lưu một tập tin tải lên với danh sách định dạng mặc định (ảnh và PDF) không giới hạn dung lượng riêng.
     */
    public UploadResponseDto store(MultipartFile file) {
        return store(file, ALLOWED_EXTENSIONS, 0);
    }

    /**
     * Lưu một tập tin vào thư mục gốc kèm kiểm tra danh sách đuôi mở rộng cho phép và dung lượng tối đa.
     */
    public UploadResponseDto store(MultipartFile file, Set<String> allowedExtensions, long maxBytes) {
        return store(file, null, allowedExtensions, maxBytes);
    }

    /**
     * Lưu file vào thư mục con (VD: "receipts") với danh sách đuôi cho phép và giới hạn dung lượng.
     */
    public UploadResponseDto store(MultipartFile file, String subDir, Set<String> allowedExtensions, long maxBytes) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Tập tin tải lên không được rỗng.");
        }
        if (maxBytes > 0 && file.getSize() > maxBytes) {
            throw new BadRequestException("\"" + file.getOriginalFilename() + "\" vượt quá "
                    + (maxBytes / (1024 * 1024)) + " MB.");
        }

        String originalFilename = StringUtils.cleanPath(Objects.requireNonNull(file.getOriginalFilename()));
        String extension = "";
        int dotIndex = originalFilename.lastIndexOf('.');
        if (dotIndex > 0) {
            extension = originalFilename.substring(dotIndex + 1).toLowerCase();
        }

        if (!allowedExtensions.contains(extension)) {
            throw new BadRequestException(allowedExtensions == ALLOWED_EXTENSIONS
                    ? "Định dạng tập tin không được hỗ trợ. Chỉ chấp nhận ảnh (JPG, PNG, WEBP, GIF, SVG) hoặc PDF."
                    : "Định dạng tập tin \"" + originalFilename + "\" không được hỗ trợ. Chỉ chấp nhận: "
                        + String.join(", ", new java.util.TreeSet<>(allowedExtensions)) + ".");
        }

        String safeFileName = UUID.randomUUID().toString() + (extension.isEmpty() ? "" : "." + extension);
        String cleanSubDir = (subDir != null && !subDir.isBlank())
                ? subDir.replace("\\", "/").replaceAll("^/+|/+$", "")
                : null;
        if (cleanSubDir != null && cleanSubDir.contains("..")) {
            throw new BadRequestException("Thư mục lưu trữ không hợp lệ.");
        }

        try {
            Path targetDir = cleanSubDir == null
                    ? this.rootLocation
                    : this.rootLocation.resolve(cleanSubDir).normalize().toAbsolutePath();
            if (!targetDir.startsWith(this.rootLocation.toAbsolutePath())) {
                throw new BadRequestException("Thư mục lưu trữ không hợp lệ.");
            }
            Files.createDirectories(targetDir);

            Path destinationFile = targetDir.resolve(safeFileName).normalize().toAbsolutePath();
            if (!destinationFile.getParent().equals(targetDir)) {
                throw new BadRequestException("Tên tập tin không hợp lệ.");
            }

            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, destinationFile, StandardCopyOption.REPLACE_EXISTING);
            }

            String publicUrl = cleanSubDir == null
                    ? "/uploads/" + safeFileName
                    : "/uploads/" + cleanSubDir + "/" + safeFileName;
            log.info("[FileStorageService] File stored successfully: {} -> {}", originalFilename, publicUrl);

            return UploadResponseDto.builder()
                    .url(publicUrl)
                    .filename(safeFileName)
                    .originalName(originalFilename)
                    .size(file.getSize())
                    .contentType(file.getContentType())
                    .build();

        } catch (IOException e) {
            log.error("[FileStorageService] Failed to store file: {}", originalFilename, e);
            throw new RuntimeException("Không thể lưu tập tin: " + originalFilename, e);
        }
    }

    /**
     * Lưu hàng loạt nhiều tập tin trong một lần tải lên và trả về danh sách thông tin URL công khai tương ứng.
     */
    public List<UploadResponseDto> storeAll(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            return List.of();
        }
        List<UploadResponseDto> results = new ArrayList<>();
        for (MultipartFile file : files) {
            if (!file.isEmpty()) {
                results.add(store(file));
            }
        }
        return results;
    }
}

