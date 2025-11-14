package com.triplog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Schema(description = "위시리스트 추가 요청")
public class WishlistAddRequest {

    @Schema(
        description = "장소 ID (Kakao Place ID)",
        example = "27338954",
        required = true
    )
    private String placeId;

    @Schema(
        description = "사용자 메모 (선택사항)",
        example = "해운대 일출 보러 가기"
    )
    private String userMemo;

    @Schema(
        description = "AI 추천 여부 (선택사항, 기본값: false)",
        example = "false",
        defaultValue = "false"
    )
    private Boolean isAiSuggested;
}
