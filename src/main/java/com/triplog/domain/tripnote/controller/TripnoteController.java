package com.triplog.domain.tripnote.controller;

import com.triplog.domain.photo.service.PhotoService;
import com.triplog.domain.tripnote.docs.TripnoteApiDocs;
import com.triplog.domain.tripnote.service.TripnoteService;
import com.triplog.dto.photo.PhotoListResponseDto;
import com.triplog.dto.photo.PhotoResponseDto;
import com.triplog.dto.tripnote.TripnoteApiResponse.TripnoteDetailResponse;
import com.triplog.dto.tripnote.TripnoteApiResponse.TripnotePageResponse;
import com.triplog.dto.tripnote.TripnoteDto.TripnoteDetailDto;
import com.triplog.dto.tripnote.TripnoteDto.TripnoteSummaryDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
@TripnoteApiDocs.TripnoteTag
@RequestMapping("/api/trip-notes")
public class TripnoteController {

    private final TripnoteService tripnoteService;
    private final PhotoService photoService;

    @PostMapping("/ai")
    @TripnoteApiDocs.CreateTripnoteWithAI
    public ResponseEntity<TripnoteDetailDto> generateTripnoteWithAI(
            @RequestHeader("X-User-Id") Long userId,
            @RequestParam Long tripId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tDate
    ) {
        return ResponseEntity.ok(
                tripnoteService.generateTripnoteWithAI(userId, tripId, tDate)
        );
    }

    @GetMapping
    @TripnoteApiDocs.GetMyTripnotes
    public ResponseEntity<TripnotePageResponse> getMyTripnotes(
            @RequestHeader("X-User-Id") Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "6") int size
    ) {
        Page<TripnoteSummaryDto> notes = tripnoteService.getMyTripnotes(userId, page, size);
        return ResponseEntity.ok(TripnotePageResponse.from(notes));
    }

    @GetMapping("/{noteId}")
    @TripnoteApiDocs.GetTripnoteDetail
    public ResponseEntity<TripnoteDetailResponse> getTripnoteDetail(
            @RequestHeader("X-User-Id") Long userId,
            @PathVariable Long noteId
    ) {
        TripnoteDetailDto dto = tripnoteService.getTripnoteDetail(userId, noteId);

        List<PhotoResponseDto> photos = photoService.getPhotosByTripnoteId(userId, noteId);

        return ResponseEntity.ok(TripnoteDetailResponse.from(dto, photos));
    }

    @PostMapping(
            value = "/{noteId}/photos",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @TripnoteApiDocs.UploadTripnotePhotos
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

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<String> handleMaxSizeException(MaxUploadSizeExceededException ex) {
        return ResponseEntity
                .badRequest()
                .body("FILE_TOO_LARGE");
    }
}