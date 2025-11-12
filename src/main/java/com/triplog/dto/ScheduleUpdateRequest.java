package com.triplog.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ScheduleUpdateRequest {
    private String arrivalTime;  // "HH:mm" format
    private Integer durationMinutes;
    private String userMemo;
}
