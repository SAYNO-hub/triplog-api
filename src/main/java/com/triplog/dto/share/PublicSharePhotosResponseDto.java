package com.triplog.dto.share;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class PublicSharePhotosResponseDto {

    private Long tripnoteId;
    private List<PublicPhotoDto> photos;

    @Getter
    @Builder
    public static class PublicPhotoDto {
        private Long photoId;
        private boolean isCover;
        private String thumbUrl;   // 320px 썸네일
        private String detailUrl;  // 1024px 상세 이미지
    }
}