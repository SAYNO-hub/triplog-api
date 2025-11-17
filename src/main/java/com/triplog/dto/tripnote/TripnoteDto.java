package com.triplog.dto.tripnote;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class TripnoteDto {

    @Getter
    @Builder
    public static class TripnoteSummaryDto {
        private Long noteId;
        private LocalDate tDate;
        private String tripTitle;
        private Long tripId;
        private String contentPreview;   // 앞부분 1~2줄 정도
        private String coverPhotoUrl;    // TODO: photo 붙이면서 채우기
        private int photoCount;          // TODO
        private LocalDateTime createdAt;
    }

    @Getter
    @Builder
    public static class TripnoteDetailDto {
        private Long noteId;
        private LocalDate tDate;
        private Long tripId;
        private String tripTitle;
        private String content;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        // TODO: photos 리스트는 photo 설계 때 추가
    }
}