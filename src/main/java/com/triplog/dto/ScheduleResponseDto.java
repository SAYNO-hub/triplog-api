package com.triplog.dto;

import com.triplog.domain.schedule.ScheduleItem;
import lombok.Builder;
import lombok.Getter;

import java.time.format.DateTimeFormatter;

@Getter
@Builder
public class ScheduleResponseDto {
    private String scheduleId;
    private String date;  // 당일치기: trip의 travelDate
    private PlaceResponseDto place;

    public static ScheduleResponseDto from(ScheduleItem item) {
        return ScheduleResponseDto.builder()
            .scheduleId(item.getId() != null ? item.getId().toString() : null)
            .date(item.getTrip().getTravelDate() != null ?
                item.getTrip().getTravelDate().format(DateTimeFormatter.ISO_LOCAL_DATE) : null)
            .place(PlaceResponseDto.from(item.getPlace()))
            .build();
    }
}
