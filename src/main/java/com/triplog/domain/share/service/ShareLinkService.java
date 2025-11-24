package com.triplog.domain.share.service;

import com.triplog.domain.photo.model.Photo;
import com.triplog.domain.photo.repository.PhotoRepository;
import com.triplog.domain.share.model.ShareLink;
import com.triplog.domain.share.repository.ShareLinkRepository;
import com.triplog.domain.tripnote.model.Tripnote;
import com.triplog.domain.tripnote.repository.TripnoteRepository;
import com.triplog.dto.share.PublicSharePhotosResponseDto;
import com.triplog.dto.share.PublicTripnoteShareResponseDto;
import com.triplog.dto.share.ShareLinkDto.ShareLinkResponse;
import jakarta.persistence.EntityNotFoundException;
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

    // 현재 활성 프로필 (없으면 prod 로 간주)
    @Value("${spring.profiles.active:local}")
    private String activeProfile;

    /**
     * 현재 실행 환경에 맞는 프론트엔드 base URL 선택
     * - 기본(default)은 prod
     * - spring.profiles.active = "local" 일 때만 로컬 URL 사용
     */
    private String getFrontendBaseUrl() {
        if ("local".equalsIgnoreCase(activeProfile)) {
            return localFrontendBaseUrl;
        }
        return prodFrontendBaseUrl;
    }

    /**
     * 공유 링크 생성
     */
    public ShareLinkResponse createShareLink(Long userId, Long noteId) {

        if (noteId == null) {
            throw new IllegalArgumentException("TRIPNOTE_ID_MUST_NOT_BE_NULL");
        }

        Tripnote tripnote = tripnoteRepository.findById(noteId)
                .orElseThrow(() -> new EntityNotFoundException("TRIPNOTE_NOT_FOUND"));

        List<ShareLink> existingLinks =
                shareLinkRepository.findByTripnoteAndOwnerOrderByCreatedAtDesc(
                        tripnote,
                        tripnote.getUser()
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
                tripnote,
                tripnote.getUser(),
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

        List<Photo> photos = photoRepository.findByTripnoteOrderByCreatedAtAsc(note);

        String coverUrl = photos.stream()
                .sorted(Comparator
                        .comparing(Photo::isCover).reversed()
                        .thenComparing(Photo::getCreatedAt))
                .map(p -> p.getCoverUrl1200() != null ? p.getCoverUrl1200() : p.getOriginalUrl())
                .findFirst()
                .orElse(null);

        return PublicTripnoteShareResponseDto.builder()
                .noteId(note.getId())
                .tripId(note.getTrip().getId())
                .tripTitle(note.getTrip().getTitle())
                .ownerNickname(note.getUser().getNickname())
                .travelDate(note.getTravelDate())
                .coverImageUrl(coverUrl)
                .content(note.getContent())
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
                .sorted(Comparator
                        .comparing(Photo::isCover).reversed()
                        .thenComparing(Photo::getCreatedAt))
                .map(photo -> PublicSharePhotosResponseDto.PublicPhotoDto.builder()
                        .photoId(photo.getId())
                        .isCover(photo.isCover())
                        .originalUrl(photo.getOriginalUrl())
                        .coverUrl1200(photo.getCoverUrl1200())
                        .detailUrl1024(photo.getDetailUrl1024())
                        .thumbUrl320(photo.getThumbUrl320())
                        .build())
                .toList();

        return PublicSharePhotosResponseDto.builder()
                .noteId(note.getId())
                .photos(photoDtos)
                .build();
    }
}