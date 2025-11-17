package com.triplog.domain.share.model;

import com.triplog.domain.tripnote.model.Tripnote;
import com.triplog.domain.user.model.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "share_links")
public class ShareLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 외부 노출용 ID (내 공유 링크 단건 조회용)
    @Column(name = "share_link_id", nullable = false, unique = true, length = 64)
    private String shareLinkId;

    // 공개 URL 토큰 (public 조회용)
    @Column(name = "share_token", nullable = false, unique = true, length = 64)
    private String shareToken;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tripnote_id", nullable = false)
    private Tripnote tripnote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User owner;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // null이면 무제한
    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    // === 팩토리 메서드 ===
    public static ShareLink create(Tripnote tripnote,
                                   User owner,
                                   String shareLinkId,
                                   String shareToken) {
        ShareLink link = new ShareLink();
        link.tripnote = tripnote;
        link.owner = owner;
        link.shareLinkId = shareLinkId;
        link.shareToken = shareToken;
        link.expiresAt = null; // 무제한
        return link;
    }

    public boolean isOwner(Long userId) {
        return owner != null && owner.getId().equals(userId);
    }

    public boolean isExpired() {
        return expiresAt != null && expiresAt.isBefore(LocalDateTime.now());
    }
}