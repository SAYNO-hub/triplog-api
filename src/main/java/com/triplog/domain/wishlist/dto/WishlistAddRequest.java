package com.triplog.domain.wishlist.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@Schema(description = "위시리스트 추가 요청")
public class WishlistAddRequest {

    @Schema(
        description = "카카오 Place ID",
        example = "27338954",
        required = true
    )
    private String kakaoPlaceId;

    @Schema(
        description = "장소 이름",
        example = "해운대 해수욕장",
        required = true
    )
    private String name;

    @Schema(
        description = "카테고리",
        example = "관광지",
        required = true
    )
    private String category;

    @Schema(
        description = "주소",
        example = "부산광역시 해운대구 우동",
        required = true
    )
    private String address;

    @Schema(
        description = "위도",
        example = "35.158698",
        required = true
    )
    private BigDecimal lat;

    @Schema(
        description = "경도",
        example = "129.160384",
        required = true
    )
    private BigDecimal lng;

    @Schema(
        description = "이미지 URL",
        example = "https://example.com/image.jpg"
    )
    private String imageUrl;

    @Schema(
        description = "전화번호",
        example = "051-123-4567"
    )
    private String phone;
}
