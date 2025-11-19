package com.triplog.dto.share;

import com.triplog.dto.photo.PhotoResponseDto;
import com.triplog.dto.tripnote.TripnoteDto.TripnoteDetailDto;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Builder
public class PublicTripnoteShareResponseDto {

    private TripnoteDetailDto tripnote;
    private List<PhotoResponseDto> photos;
    private LocalDateTime createdAt;
}