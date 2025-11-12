package com.triplog.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlaceSearchRequest {

    private String query;           // 검색어

    private BigDecimal latitude;    // 현재 위치 위도 (선택)

    private BigDecimal longitude;   // 현재 위치 경도 (선택)

    private Integer radius;         // 반경 (미터, 기본값: 5000)

    private String type;            // restaurant, cafe, tourist_attraction, etc.

    @Builder.Default
    private Integer maxResults = 20;
}
