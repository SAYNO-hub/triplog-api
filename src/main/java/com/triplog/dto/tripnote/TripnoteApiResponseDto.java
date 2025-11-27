package com.triplog.dto.tripnote;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.triplog.dto.photo.PhotoListResponseDto;
import com.triplog.dto.tripnote.TripnoteDto.TripnoteDetailDto;
import com.triplog.dto.tripnote.TripnoteDto.TripnoteSummaryDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Page;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class TripnoteApiResponseDto {

    // === 1. 리스트 응답 전체 래퍼 ===
    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TripnotePageResponse {
        private List<TripnoteCardResponse> content;
        private int page;
        private int size;
        private long totalElements;
        private int totalPages;
        private boolean hasNext;

        public static TripnotePageResponse from(Page<TripnoteSummaryDto> page) {
            List<TripnoteCardResponse> cards = page.getContent().stream()
                    .map(TripnoteCardResponse::from)
                    .toList();

            return TripnotePageResponse.builder()
                    .content(cards)
                    .page(page.getNumber())
                    .size(page.getSize())
                    .totalElements(page.getTotalElements())
                    .totalPages(page.getTotalPages())
                    .hasNext(page.hasNext())
                    .build();
        }
    }

    // === 2. 리스트용 카드 한 개 ===
    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TripnoteCardResponse {
        private TripnoteCard tripnote;      // 실제 노트 정보
        private String coverPhotoUrl;       // 카드 썸네일
        private int photoCount;             // 최대 9장 같은 개념
        private LocalDateTime createdAt;    // 노트 생성일

        private boolean shared;
        // JSON에서는 isShared 라는 이름으로만 나가게 강제
        @JsonProperty("isShared")
        public boolean isShared() {
            return shared;
        }

        public static TripnoteCardResponse from(TripnoteSummaryDto dto) {
            TripInfo tripInfo = TripInfo.builder()
                    .tripId(dto.getTripId())
                    .title(dto.getTripTitle())
                    .build();

            // 카드용 타이틀: 문서 예시처럼 "2025.11.02" 형식 (원하면 나중에 포맷 유틸로 빼도 됨)
            String title = dto.getTravelDate() != null
                    ? dto.getTravelDate().toString().replace("-", ".")
                    : "";

            TripnoteCard card = TripnoteCard.builder()
                    .noteId(dto.getNoteId())
                    .travelDate(dto.getTravelDate())
                    .title(title)
                    .content(dto.getContentPreview())
                    .trip(tripInfo)
                    .build();

            return TripnoteCardResponse.builder()
                    .tripnote(card)
                    .coverPhotoUrl(dto.getCoverPhotoUrl())
                    .photoCount(dto.getPhotoCount())
                    .createdAt(dto.getCreatedAt())
                    .shared(dto.isShared())
                    .build();
        }
    }

    // 2-1. card.tripnote
    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TripnoteCard {
        private Long noteId;
        private LocalDate travelDate;
        private String title;      // "2025.11.02" 같은 카드 제목
        private String content;    // 한두 줄 프리뷰
        private TripInfo trip;     // 여행 정보 (id + title)
    }

    // 2-2. card.tripnote.trip
    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TripInfo {
        private Long tripId;
        private String title;
    }

    // === 3. 상세 조회 응답 ===
    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TripnoteDetailResponse {
        private TripnoteDetail tripnote;

        public static TripnoteDetailResponse from(
                TripnoteDetailDto dto,
                PhotoListResponseDto photos
        ) {
            TripInfo tripInfo = TripInfo.builder()
                    .tripId(dto.getTripId())
                    .title(dto.getTripTitle())
                    .build();

            TripnoteDetail detail = TripnoteDetail.builder()
                    .noteId(dto.getNoteId())
                    .travelDate(dto.getTravelDate())
                    .content(dto.getContent())
                    .trip(tripInfo)
                    .photos(photos)
                    .createdAt(dto.getCreatedAt())
                    .build();

            return TripnoteDetailResponse.builder()
                    .tripnote(detail)
                    .build();
        }
    }

    // 3-1. 상세 tripnote 블럭
    @Getter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TripnoteDetail {
        private Long noteId;
        private LocalDate travelDate;
        private String content;
        private TripInfo trip;
        private PhotoListResponseDto photos;
        private LocalDateTime createdAt;
    }
}