package com.triplog.dto;

import com.triplog.domain.wishlist.WishlistItem;
import lombok.Builder;
import lombok.Getter;

import java.time.format.DateTimeFormatter;

@Getter
@Builder
public class WishlistResponseDto {
    private String wishlistId;
    private String status;  // "UNSET" or "SCHEDULED"
    private PlaceResponseDto place;
    private String createdAt;

    public static WishlistResponseDto from(WishlistItem item) {
        return WishlistResponseDto.builder()
            .wishlistId(item.getId() != null ? item.getId().toString() : null)
            .status(item.getIsScheduled() ? "SCHEDULED" : "UNSET")
            .place(PlaceResponseDto.from(item.getPlace()))
            .createdAt(item.getCreatedAt() != null ?
                item.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) + "Z" : null)
            .build();
    }
}
