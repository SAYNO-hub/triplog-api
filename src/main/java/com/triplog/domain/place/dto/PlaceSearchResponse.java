package com.triplog.domain.place.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlaceSearchResponse {

    private List<PlaceResult> results;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PlaceResult {
        private Long placeId;               // DB의 place ID (있으면)
        private String externalPlaceId;     // Google Place ID
        private String placeName;
        private String address;
        private BigDecimal latitude;
        private BigDecimal longitude;
        private String category;
        private String phone;
        private Float rating;
        private String photoUrl;
        private String openingHours;
        private Double distance;            // 현재 위치에서 거리 (km)
        private Boolean isInPlaceItem;      // PlaceItem에 추가된 장소인지 여부
    }
}
