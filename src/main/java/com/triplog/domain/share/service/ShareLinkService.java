package com.triplog.domain.share.service;

import com.triplog.domain.photo.model.Photo;
import com.triplog.domain.photo.repository.PhotoRepository;
import com.triplog.domain.share.model.ShareLink;
import com.triplog.domain.share.repository.ShareLinkRepository;
import com.triplog.domain.tripnote.model.Tripnote;
import com.triplog.domain.tripnote.repository.TripnoteRepository;
import com.triplog.dto.share.PublicSharePhotosResponseDto;
import com.triplog.dto.share.PublicTripnoteShareResponseDto;
import com.triplog.dto.share.ShareLinkDto.CreateRequest;
import com.triplog.dto.share.ShareLinkDto.ShareLinkResponse;
import com.triplog.dto.tripnote.TripnoteDto.TripnoteDetailDto;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;

import static com.triplog.utils.ShareLinkIdGenerator.generateShareLinkId;
import static com.triplog.utils.ShareTokenGenerator.generateShareToken;

@Service
@RequiredArgsConstructor
@Transactional
public class ShareLinkService {

    private final TripnoteRepository tripnoteRepository;
    private final ShareLinkRepository shareLinkRepository;
    private final PhotoRepository photoRepository;

    @Value("${frontend.server.prod}")
    private String prodFrontendBaseUrl;

    @Value("${frontend.server.local}")
    private String localFrontendBaseUrl;

    // 현재 활성 프로필 (없으면 local 로 간주)
    @Value("${spring.profiles.active:local}")
    private String activeProfile;

    /**
     * 현재 실행 환경에 맞는 프론트엔드 base URL 선택
     */
    private String getFrontendBaseUrl() {
        if (activeProfile.contains("prod")) {
            return prodFrontendBaseUrl;
        }
        return localFrontendBaseUrl; // 기본은 로컬
    }

    /**
     * 공유 링크 생성
     */
    public ShareLinkResponse createShareLink(Long userId, CreateRequest request) {

        Tripnote note = tripnoteRepository.findById(request.getTripnoteId())
                .orElseThrow(() -> new NoSuchElementException("TRIPNOTE_NOT_FOUND"));

        if (!note.isOwner(userId)) {
            throw new IllegalArgumentException("TRIPNOTE_FORBIDDEN");
        }

        List<ShareLink> existingLinks =
                shareLinkRepository.findByTripnoteAndOwnerOrderByCreatedAtDesc(
                        note,
                        note.getUser()
                );

        ShareLink activeLink = existingLinks.stream()
                .filter(link -> !link.isExpired())
                .findFirst()
                .orElse(null);

        if (activeLink != null) {
            // 이미 유효한 링크가 있으면 그냥 그거 반환 (새 토큰 만들지 않음)
            return ShareLinkResponse.from(activeLink, getFrontendBaseUrl());
        }

        ShareLink link = ShareLink.create(
                note,
                note.getUser(),
                generateShareLinkId(),
                generateShareToken()
        );
        ShareLink saved = shareLinkRepository.save(link);

        return ShareLinkResponse.from(saved, getFrontendBaseUrl());
    }

    /**
     * 내 공유 링크 단건 조회
     */
    @Transactional(readOnly = true)
    public ShareLinkResponse getMyShareLink(Long userId, String shareLinkId) {
        ShareLink link = shareLinkRepository.findByShareLinkIdAndOwnerId(shareLinkId, userId)
                .orElseThrow(() -> new NoSuchElementException("SHARELINK_NOT_FOUND"));

        if (link.isExpired()) {
            throw new IllegalStateException("SHARELINK_EXPIRED");
        }

        return ShareLinkResponse.from(link, getFrontendBaseUrl());
    }

    /**
     * public 공유 페이지 조회
     */
    @Transactional(readOnly = true)
    public PublicTripnoteShareResponseDto getPublicShare(String shareToken) {

        ShareLink link = shareLinkRepository.findByShareToken(shareToken)
                .orElseThrow(() -> new NoSuchElementException("INVALID_SHARELINK"));

        if (link.isExpired()) {
            throw new IllegalStateException("SHARELINK_EXPIRED");
        }

        Tripnote note = link.getTripnote();

        TripnoteDetailDto detailDto = TripnoteDetailDto.builder()
                .noteId(note.getId())
                .tDate(note.getTDate())
                .tripId(note.getTrip().getId())
                .tripTitle(note.getTrip().getTitle())
                .content(note.getContent())
                .createdAt(note.getCreatedAt())
                .updatedAt(note.getUpdatedAt())
                .build();

        // cover = true 우선, 없으면 가장 먼저 업로드된 사진 사용
        List<Photo> photos = photoRepository.findByTripnoteOrderByCreatedAtAsc(note);

        String coverUrl = photos.stream()
                .sorted(Comparator
                        .comparing(Photo::isCover).reversed()
                        .thenComparing(Photo::getCreatedAt))
                .map(Photo::getOriginalUrl)       // TODO: 리사이즈 후 cover_og_1200x630 으로 교체 예정
                .findFirst()
                .orElse(null);

        return PublicTripnoteShareResponseDto.builder()
                .noteId(note.getId())
                .tripId(note.getTrip().getId())
                .tripTitle(note.getTrip().getTitle())
                .ownerNickname(note.getUser().getNickname())
                .tDate(note.getTDate())
                .coverImageUrl(coverUrl)
                .createdAt(note.getCreatedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public PublicSharePhotosResponseDto getPublicSharePhotos(String shareToken) {

        ShareLink link = shareLinkRepository.findByShareToken(shareToken)
                .orElseThrow(() -> new NoSuchElementException("SHARE_LINK_NOT_FOUND"));

        if (link.isExpired()) {
            throw new IllegalStateException("SHARE_LINK_EXPIRED");
        }

        Tripnote note = link.getTripnote();

        List<Photo> photos = photoRepository.findByTripnoteOrderByCreatedAtAsc(note);

        List<PublicSharePhotosResponseDto.PublicPhotoDto> photoDtos = photos.stream()
                .map(photo -> PublicSharePhotosResponseDto.PublicPhotoDto.builder()
                        .photoId(photo.getId())
                        .isCover(photo.isCover())
                        // TODO: 리사이즈 적용 전까지는 originalUrl 재사용
                        .thumbUrl(photo.getOriginalUrl())
                        .detailUrl(photo.getOriginalUrl())
                        .build())
                .toList();

        return PublicSharePhotosResponseDto.builder()
                .tripnoteId(note.getId())
                .photos(photoDtos)
                .build();
    }
}