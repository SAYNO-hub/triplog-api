package com.triplog.dto;

import com.triplog.domain.place.Place;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class PlaceResponseDto {
    private String placeId;
    private String placeName;
    private String address;
    private String imageUrl;

    public static PlaceResponseDto from(Place place) {
        return PlaceResponseDto.builder()
            .placeId(place.getId() != null ? place.getId().toString() : null)
            .placeName(place.getPlaceName())
            .address(place.getAddress())
            .imageUrl(place.getPhotoUrl())
            .build();
    }
}
