package com.triplog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "여행 수정 요청 (모든 필드 선택사항)")
public class TripUpdateRequest {

    @Schema(description = "여행 제목", example = "부산 당일치기")
    private String title;

    @Schema(description = "여행 목적지", example = "부산")
    private String destination;

    @Schema(description = "여행 날짜", example = "2025-12-01")
    private LocalDate travelDate;
}
