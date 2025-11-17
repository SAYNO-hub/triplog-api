package com.triplog.domain.schedule.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Schema(description = "일정 수정 요청 (모든 필드 선택사항)")
public class ScheduleUpdateRequest {

    @Schema(
        description = "도착 시간 (HH:mm 형식)",
        example = "10:00"
    )
    private String arrivalTime;

    @Schema(
        description = "체류 시간 (분)",
        example = "90"
    )
    private Integer durationMinutes;

    @Schema(
        description = "사용자 메모",
        example = "점심 식사 후 방문"
    )
    private String userMemo;
}
