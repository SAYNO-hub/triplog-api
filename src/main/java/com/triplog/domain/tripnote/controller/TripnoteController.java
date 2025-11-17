package com.triplog.domain.tripnote.controller;

import com.triplog.domain.tripnote.service.TripnoteService;
import com.triplog.dto.tripnote.TripnoteDto.TripnoteDetailDto;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/trip-notes")
public class TripnoteController {

    private final TripnoteService tripnoteService;

    /**
     * AI 트립노트 생성 (테스트용)
     * 예: POST /api/trip-notes/ai?tripId=10&tDate=2025-11-02
     */
    @PostMapping("/ai")
    public ResponseEntity<TripnoteDetailDto> generateTripnoteWithAI(
            @RequestHeader("X-User-Id") Long userId,
            @RequestParam Long tripId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tDate
    ) {
        return ResponseEntity.ok(
                tripnoteService.generateTripnoteWithAI(tripId, tDate, userId)
        );
    }
}