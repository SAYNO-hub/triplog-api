package com.triplog.dto.share;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Builder
public class PublicTripnoteShareResponseDto {

    private Long noteId;
    private Long tripId;

    private String tripTitle;
    private String ownerNickname;

    private LocalDate travelDate;

    // 대표 이미지 1장만
    private String coverImageUrl;

    private LocalDateTime createdAt;
}