package com.triplog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Schema(description = "AI 일정 추천 요청 (raw)")
public class AIScheduleRecommendRequest {

    @Schema(
        description = "여행 ID",
        example = "1"
    )
    private String tripId;

    @Schema(
        description = "선택된 위시리스트 ID 목록",
        example = "[\"1\", \"2\", \"3\"]"
    )
    private List<String> wishlistIds;

    @Schema(
        description = "사용자 프롬프트 (요구사항)",
        example = "친구와 함께 힐링하는 여행 일정 추천해줘"
    )
    private String prompt;
}
