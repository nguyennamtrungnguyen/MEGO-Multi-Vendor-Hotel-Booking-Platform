package com.mego.backend.shared.controller;

import com.mego.backend.shared.dto.UploadResponseDto;
import com.mego.backend.shared.service.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class FileUploadController {

    private final FileStorageService fileStorageService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UploadResponseDto> uploadFile(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(fileStorageService.store(file));
    }

    @PostMapping(value = "/upload/multiple", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<List<UploadResponseDto>> uploadMultipleFiles(@RequestParam("files") List<MultipartFile> files) {
        return ResponseEntity.ok(fileStorageService.storeAll(files));
    }

    @PostMapping(value = "/partner/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UploadResponseDto> partnerUploadFile(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(fileStorageService.store(file));
    }
}

