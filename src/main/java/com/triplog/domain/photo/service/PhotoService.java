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

        boolean hasCover = photoRepository.existsByTripnoteAndIsCoverTrue(note);

        int coverIdx = 0;
        if (!hasCover) {
            coverIdx = (coverIndex == null) ? 0 : coverIndex;
            if (coverIdx < 0 || coverIdx >= files.size()) {
                coverIdx = 0;
            }
        }

        List<Photo> savedPhotos = new ArrayList<>();

        for (int i = 0; i < files.size(); i++) {
            MultipartFile file = files.get(i);

            String originalUrl = s3ImageUploadUtil.uploadImage(file, "tripnote/original/" + noteId);

            boolean isCover = !hasCover && (i == coverIdx);

            Photo saved = photoRepository.save(
                    Photo.createOriginal(note, isCover, originalUrl)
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

        Photo cover = photoRepository.findCoverByTripnote(note)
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
        String s3Key = s3ImageUploadUtil.extractKeyFromUrl(photo.getOriginalUrl());
        if (!s3Key.isEmpty()) {
            s3ImageUploadUtil.deleteImage(s3Key);
        }

        // TODO: thumb/detail/cover 도 실제로 쓰기 시작하면 여기서 각각 key 추출해서 deleteImage 호출

        // 2) DB Photo 삭제
        photoRepository.delete(photo);

        // 3) 커버 사진이 삭제되었다면 → 남은 사진 중 첫 번째를 새로운 커버로 지정
        if (wasCover) {
            // 같은 트립노트의 남은 사진 목록 (업로드 순서 기준)
            List<Photo> remainingPhotos = photoRepository.findByTripnoteOrderByCreatedAtAsc(note);

            if (!remainingPhotos.isEmpty()) {
                // 가장 먼저 업로드된 사진을 새 커버로 지정
                Photo newCover = remainingPhotos.getFirst();
                newCover.markAsCover();
                // 나머지는 false 보장됨
            }
        }
    }
}