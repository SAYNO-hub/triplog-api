package com.triplog.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.triplog.domain.schedule.ScheduleItem;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;

import java.time.format.DateTimeFormatter;

@Getter
@Builder
@Schema(description = "일정 응답")
public class ScheduleResponseDto {

    @Schema(description = "일정 ID", example = "1")
    private Long scheduleId;

    @Schema(description = "여행 제목", example = "부산 당일치기")
    private String tripTitle;

    @Schema(description = "여행 날짜", example = "2025-12-01")
    private String travelDate;

    @Schema(description = "장소 정보")
    private PlaceResponseDto place;

    @JsonIgnore
    public static ScheduleResponseDto from(ScheduleItem item) {
        return ScheduleResponseDto.builder()
            .scheduleId(item.getId())
            .tripTitle(item.getTrip() != null ? item.getTrip().getTitle() : null)
            .travelDate(item.getTrip().getTravelDate() != null ?
                item.getTrip().getTravelDate().format(DateTimeFormatter.ISO_LOCAL_DATE) : null)
            .place(PlaceResponseDto.from(item.getPlace()))
            .build();
    }
}
