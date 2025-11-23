package com.triplog.domain.tripnote.controller;

import com.triplog.domain.photo.service.PhotoService;
import com.triplog.domain.tripnote.docs.TripnoteApiDocs;
import com.triplog.domain.tripnote.service.TripnoteService;
import com.triplog.dto.photo.CoverPhotoResponseDto;
import com.triplog.dto.photo.PhotoListResponseDto;
import com.triplog.dto.tripnote.TripnoteApiResponseDto.TripnoteDetailResponse;
import com.triplog.dto.tripnote.TripnoteApiResponseDto.TripnotePageResponse;
import com.triplog.dto.tripnote.TripnoteDto.TripnoteDetailDto;
import com.triplog.dto.tripnote.TripnoteDto.TripnoteSummaryDto;
import com.triplog.dto.tripnote.TripnoteUpdateRequestDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequiredArgsConstructor
@TripnoteApiDocs.TripnoteTag
@RequestMapping("/api/trip-notes")
public class TripnoteController {

    private final TripnoteService tripnoteService;
    private final PhotoService photoService;

    @PostMapping("/draft")
    @TripnoteApiDocs.CreateTripnoteDraft
    public ResponseEntity<TripnoteDetailDto> createTripnoteDraft(
            @RequestHeader("X-User-Id") Long userId,
            @RequestParam Long tripId
    ) {
        TripnoteDetailDto dto = tripnoteService.createDraft(userId, tripId);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(dto);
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

        PhotoListResponseDto photos = photoService.getPhotosByTripnoteId(userId, noteId);

        return ResponseEntity.ok(TripnoteDetailResponse.from(dto, photos));
    }

    @PatchMapping("/{noteId}")
//    @TripnoteApiDocs.UpdateTripnote
    public ResponseEntity<TripnoteDetailDto> updateTripnote(
            @RequestHeader("X-User-Id") Long userId,
            @PathVariable Long noteId,
            @RequestBody @Valid TripnoteUpdateRequestDto request
    ) {
        TripnoteDetailDto dto = tripnoteService.updateTripnote(userId, noteId, request);
        return ResponseEntity.ok(dto);
    }

    @DeleteMapping("/{noteId}")
//    @TripnoteApiDocs.DeleteTripnote
    public ResponseEntity<Void> deleteTripnote(
            @RequestHeader("X-User-Id") Long userId,
            @PathVariable Long noteId
    ) {
        tripnoteService.deleteTripNote(userId, noteId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{noteId}/ai")
    @TripnoteApiDocs.GenerateTripnoteContentWithAI
    public ResponseEntity<TripnoteDetailDto> generateTripnoteWithAI(
            @RequestHeader("X-User-Id") Long userId,
            @RequestParam Long noteId
    ) {
        return ResponseEntity.ok(
                tripnoteService.GenerateTripnoteContentWithAI(userId, noteId)
        );
    }

    @GetMapping("/{noteId}/photos")
    @TripnoteApiDocs.GetTripnotePhotos
    public ResponseEntity<PhotoListResponseDto> getPhotos(
            @RequestHeader("X-User-Id") Long userId,
            @PathVariable Long noteId
    ) {
        PhotoListResponseDto response = photoService.getPhotosByTripnoteId(userId, noteId);
        return ResponseEntity.ok(response);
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

    @DeleteMapping("/{noteId}/photos/{photoId}")
    @TripnoteApiDocs.DeleteTripnotePhoto
    public ResponseEntity<Void> deletePhoto(
            @RequestHeader("X-User-Id") Long userId,
            @PathVariable Long noteId,
            @PathVariable Long photoId
    ) {
        photoService.deletePhoto(userId, noteId, photoId);
        return ResponseEntity.noContent().build(); // 204 No Content
    }

    @GetMapping("/{noteId}/photos/cover")
    @TripnoteApiDocs.GetTripnoteCover
    public ResponseEntity<CoverPhotoResponseDto> getCoverPhoto(
            @RequestHeader("X-User-Id") Long userId,
            @PathVariable Long noteId
    ) {
        return ResponseEntity.ok(photoService.getCoverPhoto(userId, noteId));
    }

    @PatchMapping("/{noteId}/photos/{photoId}/cover")
    @TripnoteApiDocs.ChangeTripnoteCover
    public ResponseEntity<?> changeCover(
            @RequestHeader("X-User-Id") Long userId,
            @PathVariable Long noteId,
            @PathVariable Long photoId
    ) {
        CoverPhotoResponseDto response = tripnoteService.changeCover(userId, noteId, photoId);
        return ResponseEntity.ok(response);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<String> handleMaxSizeException(MaxUploadSizeExceededException ex) {
        return ResponseEntity
                .badRequest()
                .body("FILE_TOO_LARGE");
    }
}