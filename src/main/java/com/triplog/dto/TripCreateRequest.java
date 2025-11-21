package com.triplog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "여행 생성 요청")
public class TripCreateRequest {

    @NotBlank(message = "여행 제목을 입력해주세요")
    @Schema(description = "여행 제목", example = "부산 당일치기", required = true)
    private String title;

    @NotNull(message = "여행 날짜를 입력해주세요")
    @Schema(description = "여행 날짜", example = "2025-12-01", required = true)
    private LocalDate travelDate;
}
