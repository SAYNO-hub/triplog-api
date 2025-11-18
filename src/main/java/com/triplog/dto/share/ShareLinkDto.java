package com.triplog.dto.share;

import com.triplog.domain.share.model.ShareLink;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

public class ShareLinkDto {

    @Getter
    public static class CreateRequest {
        private Long tripnoteId;
    }

    @Getter
    @Builder
    public static class ShareLinkResponse {
        private String shareLinkId;
        private Long tripnoteId;
        private String shareToken;
        private String url;
        private LocalDateTime createdAt;
        private LocalDateTime expiresAt;

        public static ShareLinkResponse from(ShareLink link, String basePublicUrl) {
            return ShareLinkResponse.builder()
                    .shareLinkId(link.getShareLinkId())
                    .tripnoteId(link.getTripnote().getId())
                    .shareToken(link.getShareToken())
                    .url(basePublicUrl + "/public/share/" + link.getShareToken())
                    .createdAt(link.getCreatedAt())
                    .expiresAt(link.getExpiresAt())
                    .build();
        }
    }
}