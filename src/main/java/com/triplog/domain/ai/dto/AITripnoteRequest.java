package com.triplog.domain.ai.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Schema(description = "AI 트립노트 생성 요청")
public class AITripnoteRequest {

    @Schema(
        description = "날짜",
        example = "2025-11-02"
    )
    private String date;

    @Schema(
        description = "일정 ID 목록",
        example = "[\"1\", \"2\", \"3\"]"
    )
    private List<String> scheduleIds;

    @Schema(
        description = "사진 ID 목록",
        example = "[\"1\", \"2\"]"
    )
    private List<String> photoIds;
}
