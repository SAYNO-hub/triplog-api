package com.triplog.dto.photo;

import com.triplog.domain.photo.model.Photo;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class PhotoListResponseDto {

    private Long noteId;
    private Long coverPhotoId;          // 현재 커버 사진 id (없으면 null)
    private List<PhotoResponseDto> photos;

    public static PhotoListResponseDto from(Long noteId, List<Photo> photos) {
        Long coverId = photos.stream()
                .filter(Photo::isCover)
                .findFirst()
                .map(Photo::getId)
                .orElse(null);

        List<PhotoResponseDto> photoDtos = photos.stream()
                .map(PhotoResponseDto::from)
                .toList();

        return PhotoListResponseDto.builder()
                .noteId(noteId)
                .coverPhotoId(coverId)
                .photos(photoDtos)
                .build();
    }

    public static PhotoListResponseDto from(List<Photo> photos) {
        if (photos.isEmpty()) {
            return PhotoListResponseDto.builder()
                    .noteId(null)
                    .coverPhotoId(null)
                    .photos(List.of())
                    .build();
        }
        Long noteId = photos.getFirst().getTripnote().getId();
        return from(noteId, photos);
    }
}