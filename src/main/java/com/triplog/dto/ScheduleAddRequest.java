package com.triplog.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ScheduleAddRequest {
    private String placeId;
    private Integer visitOrder;
    private String arrivalTime;  // "HH:mm" format
    private Integer durationMinutes;
    private String aiComment;
}
