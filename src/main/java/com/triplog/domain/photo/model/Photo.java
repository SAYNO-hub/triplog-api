package com.triplog.domain.photo.model;

import com.triplog.domain.tripnote.model.Tripnote;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

import static jakarta.persistence.GenerationType.IDENTITY;
import static lombok.AccessLevel.PROTECTED;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor(access = PROTECTED)
@Entity
@Table(name = "trip_photos")
public class Photo {

    @Id
    @GeneratedValue(strategy = IDENTITY)
    private Long id;

    // 어떤 트립노트의 사진인지
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tripnote_id", nullable = false)
    private Tripnote tripnote;

    // 대표 이미지인지 여부 (coverImage 선택용)
    @Column(nullable = false)
    private boolean isCover;

    private int order;

    // S3에 올려진 원본 이미지 URL
    @Column(nullable = false, length = 500)
    private String originalUrl;

    // 1200px 대표 이미지 (OG / 카카오 공유용)
    @Column(length = 500)
    private String coverUrl1200;

    // 320px 썸네일 (리스트 카드용)
    @Column(length = 500)
    private String thumbUrl320;

    // 1024px 상세 보기용 (선택)
    @Column(length = 500)
    private String detailUrl1024;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    // === 생성 편의 메서드 (리사이징 없이, 원본만) ===
    public static Photo createOriginal(
            Tripnote tripnote,   // ← 타입 이름 Tripnote로 맞춰줘!
            boolean isCover,
            int order,
            String originalUrl
    ) {
        return Photo.builder()
                .tripnote(tripnote)
                .isCover(isCover)
                .order(order)
                .originalUrl(originalUrl)
                .createdAt(LocalDateTime.now())
                .build();
    }

    // === 생성 편의 메서드 ===
    public static Photo create(
            Tripnote tripnote,
            boolean isCover,
            String originalUrl,
            String coverUrl1200,
            String thumbUrl320,
            String detailUrl1024
    ) {
        return Photo.builder()
                .tripnote(tripnote)
                .isCover(isCover)
                .originalUrl(originalUrl)
                .coverUrl1200(coverUrl1200)
                .thumbUrl320(thumbUrl320)
                .detailUrl1024(detailUrl1024)
                .createdAt(LocalDateTime.now())
                .build();
    }

    public void markAsCover() {
        this.isCover = true;
    }

    public void unmarkCover() {
        this.isCover = false;
    }
}