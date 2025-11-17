package com.triplog.domain.photo.service;

import com.triplog.domain.photo.model.Photo;
import com.triplog.domain.photo.repository.PhotoRepository;
import com.triplog.domain.tripnote.model.Tripnote;
import com.triplog.domain.tripnote.repository.TripnoteRepository;
import com.triplog.dto.photo.PhotoListResponseDto;
import com.triplog.dto.photo.PhotoResponseDto;
import com.triplog.utils.S3ImageUploadUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
@Transactional
public class PhotoService {

    private final TripnoteRepository tripnoteRepository;
    private final PhotoRepository photoRepository;
    private final S3ImageUploadUtil s3ImageUploadUtil;

    /**
     * 트립노트 사진 업로드
     *
     * @param userId     로그인 유저 id (소유자 검증용)
     * @param noteId     트립노트 id
     * @param files      업로드할 파일 목록
     * @param coverIndex 대표 사진으로 삼을 인덱스 (null 이거나 범위 밖이면 0으로 처리)
     */
    public PhotoListResponseDto uploadPhotos(Long userId,
                                             Long noteId,
                                             List<MultipartFile> files,
                                             Integer coverIndex) throws IOException {

        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("업로드할 파일이 없습니다.");
        }

        // 1) 노트 조회 + 소유자 검증
        Tripnote note = tripnoteRepository.findById(noteId)
                .orElseThrow(() -> new NoSuchElementException(
                        "트립노트를 찾을 수 없습니다. noteId=" + noteId));

        if (!note.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException("본인의 트립노트에만 사진을 업로드할 수 있습니다.");
        }

        // 2) coverIndex 보정
        int coverIdx = (coverIndex == null) ? 0 : coverIndex;
        if (coverIdx < 0 || coverIdx >= files.size()) {
            coverIdx = 0;
        }

        // (선택) 이미 저장된 사진들 뒤에 이어붙이기 위한 order 계산
        int baseOrder = photoRepository.findMaxOrderByTripnote(note).orElse(-1);

        List<Photo> savedPhotos = new ArrayList<>();

        for (int i = 0; i < files.size(); i++) {
            MultipartFile file = files.get(i);

            // 3) 원본만 S3 업로드
            String originalUrl = s3ImageUploadUtil.uploadImage(file, "tripnote/original/" + noteId);

            boolean isCover = (i == coverIdx);
            int order = baseOrder + 1 + i;

            // 4) DB 저장 (리사이즈 URL은 이후 작업 시 채우기)
            Photo saved = photoRepository.save(
                    Photo.createOriginal(note, isCover, order, originalUrl)
            );

            savedPhotos.add(saved);
        }

        // 5) 업로드 결과 DTO 변환
        return PhotoListResponseDto.from(savedPhotos);
    }

    @Transactional(readOnly = true)
    public List<PhotoResponseDto> getPhotosByTripnoteId(Long userId, Long noteId) {

        Tripnote note = tripnoteRepository.findById(noteId)
                .orElseThrow(() -> new NoSuchElementException("트립노트를 찾을 수 없습니다. noteId=" + noteId));

        if (!note.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException("본인의 트립노트만 조회할 수 있습니다.");
        }

        List<Photo> photos = photoRepository.findByTripnoteOrderByOrderAsc(note);

        return photos.stream()
                .map(PhotoResponseDto::from)  // 정적 팩토리 메서드로 매핑
                .toList();
    }
}