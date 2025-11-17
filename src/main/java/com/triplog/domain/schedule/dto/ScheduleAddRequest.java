package com.triplog.domain.schedule.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Schema(description = "일정 추가 요청")
public class ScheduleAddRequest {

    @Schema(
        description = "장소 ID",
        example = "1",
        required = true
    )
    private Long placeId;

    @Schema(
        description = "방문 순서",
        example = "1",
        required = true
    )
    private Integer visitOrder;

    @Schema(
        description = "도착 시간 (HH:mm 형식)",
        example = "09:00",
        required = true
    )
    private String arrivalTime;

    @Schema(
        description = "체류 시간 (분)",
        example = "60",
        required = true
    )
    private Integer durationMinutes;

    @Schema(
        description = "AI 코멘트 (선택사항)",
        example = "아침 일출 감상하기 좋은 시간입니다"
    )
    private String aiComment;
}
