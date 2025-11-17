package com.triplog.domain.schedule.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class ScheduleBatchRequest {
    private String date;  // ISO date format (yyyy-MM-dd)
    private List<String> placeIds;
}
