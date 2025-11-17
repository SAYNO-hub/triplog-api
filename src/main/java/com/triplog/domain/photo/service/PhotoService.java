package com.triplog.domain.photo.service;

import com.triplog.domain.photo.model.Photo;
import com.triplog.domain.photo.repository.PhotoRepository;
import com.triplog.domain.tripnote.model.Tripnote;
import com.triplog.domain.tripnote.repository.TripnoteRepository;
import com.triplog.dto.photo.PhotoListResponseDto;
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

    @Transactional
    public PhotoListResponseDto uploadPhotos(Long noteId,
                                             List<MultipartFile> files,
                                             int coverIndex) throws IOException {

        Tripnote note = tripnoteRepository.findById(noteId)
                .orElseThrow(() -> new NoSuchElementException(
                        "트립노트를 찾을 수 없습니다. noteId=" + noteId));

        List<Photo> savedPhotos = new ArrayList<>();

        for (int i = 0; i < files.size(); i++) {
            MultipartFile file = files.get(i);

            // 1) 원본만 S3 업로드
            String originalUrl = s3ImageUploadUtil.uploadImage(file, "tripnote/original");

            // 2) 대표 이미지 여부 (기본: 첫 번째 or coverIndex)
            boolean isCover = (i == coverIndex);

            // 3) DB 저장 (리사이즈 URL 전부 null)
            Photo saved = photoRepository.save(
                    Photo.createOriginal(note, isCover, originalUrl)
            );

            savedPhotos.add(saved);
        }

        // 4) DTO 변환 (noteId + 사진 리스트)
        return PhotoListResponseDto.from(savedPhotos);
    }
}