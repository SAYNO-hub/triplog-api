package com.triplog.domain.place.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "장소 검색 요청")
public class PlaceSearchRequest {

    @Schema(
        description = "검색어 (장소명, 카테고리 등)",
        example = "해운대 맛집",
        required = true
    )
    private String query;

    @Schema(
        description = "현재 위치 위도 (선택사항)",
        example = "35.1587"
    )
    private BigDecimal latitude;

    @Schema(
        description = "현재 위치 경도 (선택사항)",
        example = "129.1603"
    )
    private BigDecimal longitude;

    @Schema(
        description = "검색 반경 (미터, 기본값: 5000)",
        example = "5000",
        defaultValue = "5000"
    )
    private Integer radius;

    @Schema(
        description = "장소 타입 (선택사항)",
        example = "FD6",
        allowableValues = {"FD6", "CE7", "AT4"}
    )
    private String type;

    @Schema(
        description = "최대 결과 개수 (기본값: 20)",
        example = "20",
        defaultValue = "20"
    )
    @Builder.Default
    private Integer maxResults = 20;
}
