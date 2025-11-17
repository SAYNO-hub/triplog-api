package com.triplog.domain.ai.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class RecommendedPlaceDto {
    private String placeName;       // 장소명
    private String reason;          // 추천 이유
    private String category;        // 카테고리
    private String address;         // 주소
    private String roadAddress;     // 도로명 주소
    private Double latitude;        // 위도
    private Double longitude;       // 경도
    private String phone;           // 전화번호
    private String placeUrl;        // Kakao 장소 URL
    private String externalPlaceId; // Kakao Place ID
}
