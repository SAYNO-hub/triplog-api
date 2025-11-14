package com.triplog.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.triplog.domain.wishlist.WishlistItem;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;

import java.time.format.DateTimeFormatter;

@Getter
@Builder
@Schema(description = "위시리스트 응답")
public class WishlistResponseDto {

    @Schema(description = "위시리스트 ID", example = "1")
    private String wishlistId;

    @Schema(description = "장소 정보")
    private PlaceResponseDto place;

    @Schema(description = "생성일시", example = "2025-11-13T19:30:00Z")
    private String createdAt;

    @JsonIgnore
    public static WishlistResponseDto from(WishlistItem item) {
        return WishlistResponseDto.builder()
            .wishlistId(item.getId() != null ? item.getId().toString() : null)
            .place(PlaceResponseDto.from(item.getPlace()))
            .createdAt(item.getCreatedAt() != null ?
                item.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) + "Z" : null)
            .build();
    }
}
