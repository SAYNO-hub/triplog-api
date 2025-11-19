package com.triplog.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
@Schema(description = "일정 추가 요청")
public class ScheduleAddRequest {

    @NotNull(message = "장소 ID를 입력해주세요")
    @Schema(
        description = "장소 ID",
        example = "1",
        required = true
    )
    private Long placeId;

    @NotNull(message = "방문 순서를 입력해주세요")
    @Positive(message = "방문 순서는 양수여야 합니다")
    @Schema(
        description = "방문 순서",
        example = "1",
        required = true
    )
    private Integer visitOrder;

    @NotNull(message = "도착 시간을 입력해주세요")
    @JsonFormat(pattern = "HH:mm")
    @Schema(
        description = "도착 시간 (HH:mm 형식)",
        example = "09:00",
        required = true,
        type = "string"
    )
    private LocalTime arrivalTime;

    @NotNull(message = "체류 시간을 입력해주세요")
    @Positive(message = "체류 시간은 양수여야 합니다")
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
