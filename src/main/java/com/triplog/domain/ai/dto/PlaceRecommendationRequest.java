package com.triplog.domain.ai.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Schema(description = "AI 장소 추천 요청")
public class PlaceRecommendationRequest {

    @Schema(
        description = "여행 지역 또는 도시",
        example = "부산",
        required = true
    )
    @NotBlank(message = "여행 지역을 입력해주세요")
    private String location;

    @Schema(
        description = "추천 받을 장소 개수 (최소 1개, 최대 3개)",
        example = "3",
        defaultValue = "3"
    )
    @Positive(message = "추천 개수는 1 이상이어야 합니다")
    @Max(value = 3, message = "추천 개수는 최대 3개까지 가능합니다")
    private Integer count = 3;
}
