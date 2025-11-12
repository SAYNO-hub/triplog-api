package com.triplog.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class PlaceRecommendationRequest {
    @NotBlank(message = "여행 지역을 입력해주세요")
    private String location;  // 지역/도시 (예: "제주도", "강릉")

    @Positive(message = "추천 개수는 1 이상이어야 합니다")
    @Max(value = 10, message = "추천 개수는 최대 10개까지 가능합니다")
    private Integer count = 3;  // 추천 받을 장소 개수 (기본 3개)
}
