package com.triplog.domain.photo.controller;

import com.triplog.domain.photo.service.PhotoService;
import com.triplog.dto.photo.PhotoListResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/trip-notes/{noteId}")
public class PhotoController {

    private final PhotoService photoService;

    @PostMapping(
            value = "/photos",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<PhotoListResponseDto> uploadPhotos(
            @RequestHeader("X-User-Id") Long userId,
            @PathVariable Long noteId,
            @RequestPart("files") List<MultipartFile> files,
            @RequestParam(value = "coverIndex", defaultValue = "0") int coverIndex
    ) throws IOException {

        PhotoListResponseDto result = photoService.uploadPhotos(userId, noteId, files, coverIndex);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(result);
    }

}
