package com.triplog.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.triplog.domain.trip.Trip;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "여행 응답")
public class TripResponseDto {

    @Schema(description = "여행 ID", example = "1")
    private String tripId;

    @Schema(description = "사용자 ID", example = "1")
    private String userId;

    @Schema(description = "여행 제목", example = "부산 당일치기")
    private String title;

    @Schema(description = "여행 날짜", example = "2025-12-01")
    private LocalDate date;

    @Schema(description = "생성일시", example = "2025-11-13T19:30:00Z")
    private String createdAt;

    @JsonIgnore
    public static TripResponseDto from(Trip trip) {
        return TripResponseDto.builder()
            .tripId(trip.getId() != null ? trip.getId().toString() : null)
            .userId(trip.getUser() != null && trip.getUser().getId() != null ?
                trip.getUser().getId().toString() : null)
            .title(trip.getTitle())
            .date(trip.getTravelDate())
            .createdAt(trip.getCreatedAt() != null ? trip.getCreatedAt().toString() + "Z" : null)
            .build();
    }
}
