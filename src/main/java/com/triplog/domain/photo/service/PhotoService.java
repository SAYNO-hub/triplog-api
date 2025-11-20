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
    private final PhotoResizeService photoResizeService;

    public PhotoListResponseDto uploadPhotos(Long userId,
                                             Long noteId,
                                             List<MultipartFile> files,
                                             Integer coverIndex) throws IOException {

        Tripnote note = tripnoteRepository.findById(noteId)
                .orElseThrow(() -> new NoSuchElementException("TRIPNOTE_NOT_FOUND"));

        if (!note.isOwner(userId)) {
            throw new IllegalArgumentException("PHOTO_UPLOAD_FORBIDDEN");
        }

        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("NO_FILES_UPLOADED");
        }

        long existingCount = photoRepository.countByTripnote(note);
        int newCount = files.size();

        int MAX_PHOTO_COUNT_PER_NOTE = 9;
        if (existingCount + newCount > MAX_PHOTO_COUNT_PER_NOTE) {
            throw new IllegalStateException("PHOTO_LIMIT_EXCEEDED");
        }

        boolean hasExistingCover = photoRepository.existsByTripnoteAndIsCoverTrue(note);

        int coverIdx = 0;
        if (!hasExistingCover) {
            coverIdx = (coverIndex == null) ? 0 : coverIndex;
            if (coverIdx < 0 || coverIdx >= files.size()) {
                coverIdx = 0; // 잘못 들어오면 0으로 보정
            }
        }

        List<Photo> savedPhotos = new ArrayList<>();

        for (int i = 0; i < files.size(); i++) {
            MultipartFile file = files.get(i);

            PhotoResizeService.ResizedPhotoUrls urls =
                    photoResizeService.resizeAndUploadAllSizes(file, noteId);

            boolean isCover = !hasExistingCover && (i == coverIdx);

            Photo saved = photoRepository.save(
                    Photo.create(
                            note,
                            isCover,
                            urls.getOriginalUrl(),
                            urls.getCoverUrl1200(),
                            urls.getThumbUrl320(),
                            urls.getDetailUrl1024()
                    )
            );
            savedPhotos.add(saved);
        }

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

        Photo cover = photoRepository.findFirstByTripnoteAndIsCoverTrueOrderByCreatedAtAsc(note)
                .orElseThrow(() -> new NoSuchElementException("COVER_PHOTO_NOT_FOUND"));

        return CoverPhotoResponseDto.from(cover, note);
    }

    @Transactional
    public void deletePhoto(Long userId, Long noteId, Long photoId) {
        Photo photo = photoRepository.findById(photoId)
                .orElseThrow(() -> new NoSuchElementException("PHOTO_NOT_FOUND"));

        Tripnote note = photo.getTripnote();

        if (!note.getId().equals(noteId)) {
            throw new IllegalArgumentException("PHOTO_NOT_IN_TRIPNOTE");
        }

        if (!note.isOwner(userId)) {
            throw new IllegalArgumentException("TRIPNOTE_ACCESS_DENIED");
        }

        boolean wasCover = photo.isCover(); // 삭제 대상이 커버였는지 기억

        // 1) S3 객체 삭제
        deleteIfExists(photo.getOriginalUrl());
        deleteIfExists(photo.getCoverUrl1200());
        deleteIfExists(photo.getThumbUrl320());
        deleteIfExists(photo.getDetailUrl1024());

        // 2) DB Photo 삭제
        photoRepository.delete(photo);

        // 3) 커버 사진이 삭제되었다면 → 남은 사진 중 첫 번째를 새로운 커버로 지정
        if (wasCover) {
            List<Photo> remainingPhotos = photoRepository.findByTripnoteOrderByCreatedAtAsc(note);

            if (!remainingPhotos.isEmpty()) {
                Photo newCover = remainingPhotos.getFirst();
                newCover.markAsCover();
            }
        }
    }

    private void deleteIfExists(String url) {
        if (url == null || url.isEmpty()) return;

        String key = s3ImageUploadUtil.extractKeyFromUrl(url);
        if (key != null && !key.isEmpty()) {
            s3ImageUploadUtil.deleteImage(key);
        }
    }
}