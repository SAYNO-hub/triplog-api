package com.triplog.dto;

import com.triplog.domain.wishlist.Wishlist;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WishlistDto {

    private Long id;
    private Long tripId;
    private PlaceInfo place;
    private String visitStatus;
    private Boolean isAiSuggested;
    private Boolean isUserSaved;
    private String userMemo;
    private LocalDateTime visitedAt;
    private Float userRating;
    private LocalDateTime createdAt;
    private Double distance;  // 여행 목적지에서의 거리 (km)

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PlaceInfo {
        private Long id;
        private String placeName;
        private String address;
        private BigDecimal latitude;
        private BigDecimal longitude;
        private String category;
        private String phone;
        private Float rating;
        private String photoUrl;
        private String openingHours;
    }

    // Entity -> DTO 변환
    public static WishlistDto from(Wishlist wishlist) {
        return WishlistDto.builder()
            .id(wishlist.getId())
            .tripId(wishlist.getTrip().getId())
            .place(PlaceInfo.builder()
                .id(wishlist.getPlace().getId())
                .placeName(wishlist.getPlace().getPlaceName())
                .address(wishlist.getPlace().getAddress())
                .latitude(wishlist.getPlace().getLatitude())
                .longitude(wishlist.getPlace().getLongitude())
                .category(wishlist.getPlace().getCategory())
                .phone(wishlist.getPlace().getPhone())
                .rating(wishlist.getPlace().getRating())
                .photoUrl(wishlist.getPlace().getPhotoUrl())
                .openingHours(wishlist.getPlace().getOpeningHours())
                .build())
            .visitStatus(wishlist.getVisitStatus().name())
            .isAiSuggested(wishlist.getIsAiSuggested())
            .isUserSaved(wishlist.getIsUserSaved())
            .userMemo(wishlist.getUserMemo())
            .visitedAt(wishlist.getVisitedAt())
            .userRating(wishlist.getUserRating())
            .createdAt(wishlist.getCreatedAt())
            .build();
    }

    // 요청 DTO
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateRequest {
        private Long placeId;           // 기존 Place ID (있으면)
        private String externalPlaceId; // Google Place ID (없으면 검색해서 생성)
        private String userMemo;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateRequest {
        private String userMemo;
        private Float userRating;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MarkVisitedRequest {
        private LocalDateTime visitedAt;
        private Float userRating;
        private String userMemo;
    }
}
