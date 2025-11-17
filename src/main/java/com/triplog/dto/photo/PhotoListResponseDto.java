package com.triplog.dto.photo;

import com.triplog.domain.photo.model.Photo;

import java.util.List;

public record PhotoListResponseDto(
        Long noteId,
        List<PhotoResponseDto> photos
) {
    public static PhotoListResponseDto from(List<Photo> entities) {
        Long noteId = entities.isEmpty()
                ? null
                : entities.getFirst().getTripnote().getId();

        return new PhotoListResponseDto(
                noteId,
                entities.stream()
                        .map(PhotoResponseDto::from)
                        .toList()
        );
    }
}