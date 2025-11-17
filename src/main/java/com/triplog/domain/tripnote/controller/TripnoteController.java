package com.triplog.domain.tripnote.controller;

import com.triplog.domain.photo.service.PhotoService;
import com.triplog.domain.tripnote.docs.TripnoteApiDocs;
import com.triplog.domain.tripnote.service.TripnoteService;
import com.triplog.dto.photo.PhotoResponseDto;
import com.triplog.dto.tripnote.TripnoteApiResponse.TripnoteDetailResponse;
import com.triplog.dto.tripnote.TripnoteApiResponse.TripnotePageResponse;
import com.triplog.dto.tripnote.TripnoteDto.TripnoteDetailDto;
import com.triplog.dto.tripnote.TripnoteDto.TripnoteSummaryDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
        TripnoteDetailDto dto = tripnoteService.getTripnoteDetail(noteId, userId);

        List<PhotoResponseDto> photos = photoService.getPhotosByTripnoteId(noteId, userId);

        return ResponseEntity.ok(TripnoteDetailResponse.from(dto, photos));
    }

}