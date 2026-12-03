package com.mego.backend.shared.controller;

import com.mego.backend.shared.dto.UploadResponseDto;
import com.mego.backend.shared.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * REST Controller cung cấp các API tải lên tập tin đơn lẻ và hàng loạt cho người dùng và đối tác.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class FileUploadController {

    private final FileStorageService fileStorageService;

    /**
     * Tải lên một tập tin đơn lẻ (`POST /api/upload`) và trả về đường dẫn URL truy cập.
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UploadResponseDto> uploadFile(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(fileStorageService.store(file));
    }

    /**
     * Tải lên nhiều tập tin cùng lúc (`POST /api/upload/multiple`).
     */
    @PostMapping(value = "/upload/multiple", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<List<UploadResponseDto>> uploadMultipleFiles(@RequestParam("files") List<MultipartFile> files) {
        return ResponseEntity.ok(fileStorageService.storeAll(files));
    }

    /**
     * Tải lên tập tin dành cho luồng quản lý khách sạn/phòng của Đối tác (`POST /api/partner/upload`).
     */
    @PostMapping(value = "/partner/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UploadResponseDto> partnerUploadFile(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(fileStorageService.store(file));
    }
}

