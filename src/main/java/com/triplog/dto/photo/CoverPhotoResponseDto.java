package com.triplog.dto.photo;

import com.triplog.domain.photo.model.Photo;
import com.triplog.domain.tripnote.model.Tripnote;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class CoverPhotoResponseDto {

    private Long noteId;
    private Long coverPhotoId;
    private PhotoResponseDto coverPhoto;

    public static CoverPhotoResponseDto of(Long noteId, PhotoResponseDto coverPhoto) {
        return CoverPhotoResponseDto.builder()
                .noteId(noteId)
                .coverPhotoId(coverPhoto.getPhotoId())
                .coverPhoto(coverPhoto)
                .build();
    }

    public static CoverPhotoResponseDto from(Photo cover, Tripnote note) {
        return CoverPhotoResponseDto.builder()
                .noteId(note.getId())
                .coverPhotoId(cover.getId())
                .coverPhoto(PhotoResponseDto.from(cover))
                .build();
    }
}