package com.triplog.domain.share.controller;

import com.triplog.domain.share.docs.ShareLinkApiDocs;
import com.triplog.domain.share.service.ShareLinkService;
import com.triplog.dto.share.PublicSharePhotosResponseDto;
import com.triplog.dto.share.PublicTripnoteShareResponseDto;
import com.triplog.dto.share.ShareLinkDto.CreateRequest;
import com.triplog.dto.share.ShareLinkDto.ShareLinkResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@ShareLinkApiDocs.ShareLinkTag
@RequestMapping("/api")
public class ShareLinkController {

    private final ShareLinkService shareLinkService;

    // === 1) 공유 링크 생성 (Auth 필요) ===
    @PostMapping("/share-links")
    @ShareLinkApiDocs.CreateShareLink
    public ResponseEntity<ShareLinkResponse> createShareLink(
            @RequestHeader("X-User-Id") Long userId,
            @RequestBody CreateRequest request
    ) {
        ShareLinkResponse response = shareLinkService.createShareLink(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // === 2) 내 공유 링크 단건 조회 (Auth 필요) ===
    @GetMapping("/share-links/{shareLinkId}")
    @ShareLinkApiDocs.GetMyShareLink
    public ResponseEntity<ShareLinkResponse> getMyShareLink(
            @RequestHeader("X-User-Id") Long userId,
            @PathVariable String shareLinkId
    ) {
        ShareLinkResponse response = shareLinkService.getMyShareLink(userId, shareLinkId);
        return ResponseEntity.ok(response);
    }

    // === 3) (Public) 공유 링크 메타 조회 ===
    @GetMapping("/public/share/{shareToken}")
    @SecurityRequirement(name = "")
    @ShareLinkApiDocs.GetPublicShareMeta
    public ResponseEntity<PublicTripnoteShareResponseDto> getPublicShare(
            @PathVariable String shareToken
    ) {
        PublicTripnoteShareResponseDto response = shareLinkService.getPublicShare(shareToken);
        return ResponseEntity.ok(response);
    }

    // === 4) (Public) 공유 링크 사진 리스트 조회 ===
    @GetMapping("/public/share/{shareToken}/photos")
    @ShareLinkApiDocs.GetPublicSharePhotos
    public ResponseEntity<PublicSharePhotosResponseDto> getPublicSharePhotos(
            @PathVariable String shareToken
    ) {
        PublicSharePhotosResponseDto response = shareLinkService.getPublicSharePhotos(shareToken);
        return ResponseEntity.ok(response);
    }
}