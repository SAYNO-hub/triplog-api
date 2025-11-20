package com.triplog.dto.share;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class PublicSharePhotosResponseDto {

    private Long noteId;
    private List<PublicPhotoDto> photos;

    @Getter
    @Builder
    public static class PublicPhotoDto {
        private Long photoId;
        private boolean isCover;
        private String originalUrl;
        private String coverUrl1200;
        private String detailUrl1024;
        private String thumbUrl320;
    }
}