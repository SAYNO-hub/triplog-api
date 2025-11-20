package com.triplog.domain.photo.service;

import com.triplog.utils.S3ImageUploadUtil;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class PhotoResizeService {

    private final S3ImageUploadUtil s3ImageUploadUtil;

    @Getter
    @Builder
    public static class ResizedPhotoUrls {
        private String originalUrl;
        private String thumbUrl320;
        private String detailUrl1024;
        private String coverUrl1200;
    }

    public ResizedPhotoUrls resizeAndUploadAllSizes(MultipartFile file, Long noteId) throws IOException {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("업로드할 파일이 없습니다.");
        }

        // 확장자/파일명 공통 prefix
        String originalFilename = file.getOriginalFilename();
        String ext = getFileExtension(originalFilename);
        if (ext.isEmpty()) {
            ext = ".jpg"; // 기본값
        }
        String baseName = UUID.randomUUID().toString();

        String contentType = file.getContentType() != null ? file.getContentType() : "image/jpeg";

        // 1) 원본 그대로 업로드
        byte[] originalBytes = file.getBytes();
        String originalUrl = s3ImageUploadUtil.uploadBytes(
                originalBytes,
                contentType,
                "tripnote/original/" + noteId,
                baseName + ext
        );

        // 2) 320 썸네일
        byte[] thumbBytes = resizeBytes(originalBytes, 320);
        String thumbUrl = s3ImageUploadUtil.uploadBytes(
                thumbBytes,
                "image/jpeg",
                "tripnote/thumb/" + noteId,
                baseName + "_thumb" + ext
        );

        // 3) 1024 상세
        byte[] detailBytes = resizeBytes(originalBytes, 1024);
        String detailUrl = s3ImageUploadUtil.uploadBytes(
                detailBytes,
                "image/jpeg",
                "tripnote/detail/" + noteId,
                baseName + "_detail" + ext
        );

        // 4) 1200 커버
        byte[] coverBytes = resizeBytes(originalBytes, 1200);
        String coverUrl = s3ImageUploadUtil.uploadBytes(
                coverBytes,
                "image/jpeg",
                "tripnote/cover/" + noteId,
                baseName + "_cover" + ext
        );

        return ResizedPhotoUrls.builder()
                .originalUrl(originalUrl)
                .thumbUrl320(thumbUrl)
                .detailUrl1024(detailUrl)
                .coverUrl1200(coverUrl)
                .build();
    }

    private String getFileExtension(String fileName) {
        if (fileName == null || !fileName.contains(".")) return "";
        return fileName.substring(fileName.lastIndexOf("."));
    }

    private byte[] resizeBytes(byte[] originalBytes, int targetWidth) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Thumbnails.of(new java.io.ByteArrayInputStream(originalBytes))
                .width(targetWidth)       // 가로 기준 리사이즈 (세로는 비율 유지)
                .outputFormat("jpg")
                .toOutputStream(baos);
        return baos.toByteArray();
    }
}