package com.triplog.domain.photo.service;

import com.triplog.domain.photo.model.Photo;
import com.triplog.domain.photo.repository.PhotoRepository;
import com.triplog.domain.tripnote.model.Tripnote;
import com.triplog.domain.tripnote.repository.TripnoteRepository;
import com.triplog.dto.photo.CoverPhotoResponseDto;
import com.triplog.dto.photo.PhotoListResponseDto;
import com.triplog.utils.S3ImageUploadUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
@Transactional
public class PhotoService {

    private final TripnoteRepository tripnoteRepository;
    private final PhotoRepository photoRepository;
    private final S3ImageUploadUtil s3ImageUploadUtil;

    public PhotoListResponseDto uploadPhotos(Long userId,
                                             Long noteId,
                                             List<MultipartFile> files,
                                             Integer coverIndex) throws IOException {

        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("NO_FILES_UPLOADED");
        }

        // 1) 노트 조회 + 소유자 검증
        Tripnote note = tripnoteRepository.findById(noteId)
                .orElseThrow(() -> new NoSuchElementException(
                        "트립노트를 찾을 수 없습니다. tripnoteId=" + noteId));

        if (!note.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException("PHOTO_UPLOAD_FORBIDDEN");
        }

        // 2) coverIndex 보정
        int coverIdx = (coverIndex == null) ? 0 : coverIndex;
        if (coverIdx < 0 || coverIdx >= files.size()) {
            coverIdx = 0;
        }

        List<Photo> savedPhotos = new ArrayList<>();

        for (int i = 0; i < files.size(); i++) {
            MultipartFile file = files.get(i);

            // 3) 원본만 S3 업로드
            String originalUrl = s3ImageUploadUtil.uploadImage(file, "tripnote/original/" + noteId);

            boolean isCover = (i == coverIdx);

            Photo saved = photoRepository.save(
                    Photo.createOriginal(note, isCover, originalUrl)
            );

            savedPhotos.add(saved);
        }

        // 4) 업로드 결과 DTO 변환
        return PhotoListResponseDto.from(savedPhotos);
    }

    @Transactional(readOnly = true)
    public PhotoListResponseDto getPhotosByTripnoteId(Long userId, Long noteId) {

        Tripnote note = tripnoteRepository.findById(noteId)
                .orElseThrow(() -> new NoSuchElementException("TRIPNOTE_NOT_FOUND"));

        if (!note.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException("TRIPNOTE_ACCESS_DENIED");
        }

        // 1) createdAt 기준 정렬
        List<Photo> photos = photoRepository.findByTripnoteOrderByCreatedAtAsc(note);

        // 2) 커버 먼저, 그 다음 createdAt 순으로 다시 정렬
        List<Photo> sorted = photos.stream()
                .sorted(Comparator
                        .comparing(Photo::isCover).reversed()   // isCover = true 먼저
                        .thenComparing(Photo::getCreatedAt))    // 그 안에서는 업로드 순서
                .toList();

        return PhotoListResponseDto.from(note.getId(), sorted);
    }

    @Transactional(readOnly = true)
    public CoverPhotoResponseDto getCoverPhoto(Long userId, Long noteId) {
        Tripnote note = tripnoteRepository.findById(noteId)
                .orElseThrow(() -> new NoSuchElementException("TRIPNOTE_NOT_FOUND"));

        if (!note.isOwner(userId)) {
            throw new IllegalArgumentException("TRIPNOTE_ACCESS_DENIED");
        }

        Photo cover = photoRepository.findCoverByTripnote(note)
                .orElseThrow(() -> new NoSuchElementException("COVER_PHOTO_NOT_FOUND"));

        return CoverPhotoResponseDto.from(cover, note);
    }
}