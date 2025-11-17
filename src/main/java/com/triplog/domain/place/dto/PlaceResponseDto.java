package com.triplog.domain.place.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.triplog.domain.place.Place;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;

@Getter
@Builder
@Schema(description = "장소 응답")
public class PlaceResponseDto {

    @Schema(description = "장소 ID", example = "1")
    private String placeId;

    @Schema(description = "카카오 Place ID", example = "27338954")
    private String kakaoPlaceId;

    @Schema(description = "장소명", example = "해운대 해수욕장")
    private String name;

    @Schema(description = "카테고리", example = "관광지")
    private String category;

    @Schema(description = "주소", example = "부산광역시 해운대구 우동")
    private String address;

    @Schema(description = "위도", example = "35.158698")
    private BigDecimal lat;

    @Schema(description = "경도", example = "129.160384")
    private BigDecimal lng;

    @Schema(description = "이미지 URL", example = "https://example.com/image.jpg")
    private String imageUrl;

    @Schema(description = "전화번호", example = "051-123-4567")
    private String phone;

    @JsonIgnore
    public static PlaceResponseDto from(Place place) {
        return PlaceResponseDto.builder()
            .placeId(place.getId() != null ? place.getId().toString() : null)
            .kakaoPlaceId(place.getExternalPlaceId())
            .name(place.getPlaceName())
            .category(place.getCategory())
            .address(place.getAddress())
            .lat(place.getLatitude())
            .lng(place.getLongitude())
            .imageUrl(place.getPhotoUrl())
            .phone(place.getPhone())
            .build();
    }
}
