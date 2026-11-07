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

@Service
@Slf4j
public class FileStorageService {

    @Value("${mego.upload.dir:./uploads}")
    private String uploadDir;

    private Path rootLocation;

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "webp", "gif", "svg", "pdf"
    );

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

    public UploadResponseDto store(MultipartFile file) {
        return store(file, ALLOWED_EXTENSIONS, 0);
    }

    /**
     * Lưu file với danh sách đuôi cho phép và giới hạn dung lượng riêng (maxBytes ≤ 0 = không giới hạn thêm).
     * Dùng cho ticket hỗ trợ (cho phép .log/.txt/.json) và giấy tờ đăng ký đối tác (≤ 15MB).
     */
    public UploadResponseDto store(MultipartFile file, Set<String> allowedExtensions, long maxBytes) {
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

        try {
            Path destinationFile = this.rootLocation.resolve(safeFileName).normalize().toAbsolutePath();
            if (!destinationFile.getParent().equals(this.rootLocation.toAbsolutePath())) {
                throw new BadRequestException("Tên tập tin không hợp lệ.");
            }

            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, destinationFile, StandardCopyOption.REPLACE_EXISTING);
            }

            String publicUrl = "/uploads/" + safeFileName;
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

