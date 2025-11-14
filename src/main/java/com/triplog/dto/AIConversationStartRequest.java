package com.triplog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Schema(description = "AI 대화 시작 요청")
public class AIConversationStartRequest {

    @Schema(
        description = "선택된 위시리스트 ID 목록 (선택사항, 비어있으면 '오늘 포함' 선택된 항목 사용)",
        example = "[\"1\", \"2\", \"3\"]"
    )
    private List<String> selectedWishlistIds;
}
