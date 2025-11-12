package com.triplog.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
public class ScheduleReorderRequest {
    private Map<String, Integer> orders;  // scheduleId -> newOrder
}
