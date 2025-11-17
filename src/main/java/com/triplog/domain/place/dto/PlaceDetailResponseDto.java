package com.triplog.domain.place.dto;

import com.triplog.domain.place.Place;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class PlaceDetailResponseDto {
    private String id;
    private String placeName;
    private String address;
    private Double latitude;
    private Double longitude;
    private String category;
    private String phone;
    private Float rating;
    private String photoUrl;
    private String openingHours;
    private String externalPlaceId;

    public static PlaceDetailResponseDto from(Place place) {
        return PlaceDetailResponseDto.builder()
            .id(place.getId() != null ? place.getId().toString() : null)
            .placeName(place.getPlaceName())
            .address(place.getAddress())
            .latitude(place.getLatitude() != null ? place.getLatitude().doubleValue() : null)
            .longitude(place.getLongitude() != null ? place.getLongitude().doubleValue() : null)
            .category(place.getCategory())
            .phone(place.getPhone())
            .rating(place.getRating())
            .photoUrl(place.getPhotoUrl())
            .openingHours(place.getOpeningHours())
            .externalPlaceId(place.getExternalPlaceId())
            .build();
    }
}
