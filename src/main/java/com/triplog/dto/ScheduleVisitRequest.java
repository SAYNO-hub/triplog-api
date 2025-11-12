package com.triplog.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ScheduleVisitRequest {
    private Float rating;
    private String memo;
}
