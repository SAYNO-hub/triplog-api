package com.triplog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Schema(description = "일정 일괄 추가 요청")
public class ScheduleBatchRequest {

    @Schema(description = "여행 날짜 (ISO 형식: yyyy-MM-dd)", example = "2025-12-01")
    private String travelDate;  // ISO date format (yyyy-MM-dd)

    @NotEmpty(message = "장소 ID 목록은 비어있을 수 없습니다")
    @Schema(description = "일괄 추가할 장소 ID 목록", example = "[1, 2, 3]", required = true)
    private List<Long> placeIds;
}
