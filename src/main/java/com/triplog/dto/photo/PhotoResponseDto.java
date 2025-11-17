package com.triplog.dto.photo;

import com.triplog.domain.photo.model.Photo;

public record PhotoResponseDto(
        Long photoId,
        boolean isCover,
        String originalUrl,
        String coverUrl1200,
        String thumbUrl320,
        String detailUrl1024
) {
    public static PhotoResponseDto from(Photo photo) {
        return new PhotoResponseDto(
                photo.getId(),
                photo.isCover(),
                photo.getOriginalUrl(),
                photo.getCoverUrl1200(),
                photo.getThumbUrl320(),
                photo.getDetailUrl1024()
        );
    }
}