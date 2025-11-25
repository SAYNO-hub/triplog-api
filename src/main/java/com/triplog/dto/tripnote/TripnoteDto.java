package com.triplog.dto.tripnote;

import com.triplog.domain.tripnote.model.Tripnote;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class TripnoteDto {

    @Getter
    @Builder
    public static class TripnoteSummaryDto {
        private Long noteId;
        private LocalDate travelDate;
        private String tripTitle;
        private Long tripId;
        private String contentPreview;   // 앞부분 1~2줄 정도
        private String coverPhotoUrl;
        private int photoCount;
        private LocalDateTime createdAt;
        private boolean isShared;

        public static TripnoteSummaryDto from(Tripnote note, String coverUrl, int photoCount, boolean isShared) {
            return TripnoteSummaryDto.builder()
                    .noteId(note.getId())
                    .travelDate(note.getTravelDate())
                    .tripTitle(note.getTrip().getTitle())
                    .tripId(note.getTrip().getId())
                    .contentPreview(note.getContent())
                    .coverPhotoUrl(coverUrl)
                    .photoCount(photoCount)
                    .createdAt(note.getCreatedAt())
                    .isShared(isShared)
                    .build();
        }
    }

    @Getter
    @Builder
    public static class TripnoteDetailDto {
        private Long noteId;
        private LocalDate travelDate;
        private Long tripId;
        private String tripTitle;
        private String content;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;

        // NOTE: 사진 리스트는 PhotoListResponseDto로 분리해서 응답함
        // (TripnoteDetailResponse에서 tripnote + photos를 함께 묶어서 반환)

        public static TripnoteDetailDto from(Tripnote note) {
            return TripnoteDetailDto.builder()
                    .noteId(note.getId())
                    .travelDate(note.getTravelDate())
                    .tripId(note.getTrip().getId())
                    .tripTitle(note.getTrip().getTitle())
                    .content(note.getContent())
                    .createdAt(note.getCreatedAt())
                    .updatedAt(note.getUpdatedAt())
                    .build();
        }
    }
}