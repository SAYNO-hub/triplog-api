package com.triplog.domain.schedule.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.triplog.domain.schedule.ScheduleItem;
import com.triplog.domain.place.dto.PlaceResponseDto;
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

    @Schema(description = "여행 날짜", example = "2025-12-01")
    private String date;

    @Schema(description = "장소 정보")
    private PlaceResponseDto place;

    @JsonIgnore
    public static ScheduleResponseDto from(ScheduleItem item) {
        return ScheduleResponseDto.builder()
            .scheduleId(item.getId())
            .date(item.getTrip().getTravelDate() != null ?
                item.getTrip().getTravelDate().format(DateTimeFormatter.ISO_LOCAL_DATE) : null)
            .place(PlaceResponseDto.from(item.getPlace()))
            .build();
    }
}
