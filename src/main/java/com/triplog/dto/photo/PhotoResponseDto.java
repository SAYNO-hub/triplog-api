 package com.triplog.dto.photo;

import com.triplog.domain.photo.model.Photo;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class PhotoResponseDto {

    private Long photoId;
    private boolean isCover;

    private String originalUrl;
    private String coverUrl1200;
    private String thumbUrl320;
    private String detailUrl1024;

    private LocalDateTime createdAt;

    public static PhotoResponseDto from(Photo photo) {
        return PhotoResponseDto.builder()
                .photoId(photo.getId())
                .isCover(photo.isCover())
                .originalUrl(photo.getOriginalUrl())
                .coverUrl1200(photo.getCoverUrl1200())
                .thumbUrl320(photo.getThumbUrl320())
                .detailUrl1024(photo.getDetailUrl1024())
                .createdAt(photo.getCreatedAt())
                .build();
    }
}