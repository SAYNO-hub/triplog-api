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
    private String coverImageUrl;
    private String content;
    private LocalDateTime createdAt;
}