package com.triplog.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.triplog.domain.place.Place;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@Schema(description = "장소 응답")
public class PlaceResponseDto {

    @Schema(description = "장소 ID", example = "1")
    private String placeId;

    @Schema(description = "장소명", example = "해운대 해수욕장")
    private String placeName;

    @Schema(description = "주소", example = "부산광역시 해운대구 우동")
    private String address;

    @Schema(description = "이미지 URL", example = "https://example.com/image.jpg")
    private String imageUrl;

    @JsonIgnore
    public static PlaceResponseDto from(Place place) {
        return PlaceResponseDto.builder()
            .placeId(place.getId() != null ? place.getId().toString() : null)
            .placeName(place.getPlaceName())
            .address(place.getAddress())
            .imageUrl(place.getPhotoUrl())
            .build();
    }
}
