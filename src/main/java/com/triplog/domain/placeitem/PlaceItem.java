package com.triplog.domain.placeitem;

import com.triplog.domain.place.Place;
import com.triplog.domain.trip.Trip;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalTime;
import java.time.LocalDateTime;

/**
 * PlaceItem: Wishlist + ScheduleItem 통합 엔티티
 * 당일치기 여행 컨셉으로, 방문 전/후 구분 없이 하나의 엔티티로 관리
 */
@Entity
@Table(name = "place_items", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"trip_id", "place_id"})
})
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class PlaceItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "place_id", nullable = false)
    private Place place;

    /**
     * 방문 순서 (1, 2, 3...)
     * AI가 일정을 짜기 전에는 null
     * AI가 순서를 정하면 값이 채워짐
     */
    private Integer visitOrder;

    /**
     * 도착 예정 시간 (AI가 제안)
     */
    private LocalTime arrivalTime;

    /**
     * 체류 시간 (분)
     */
    private Integer durationMinutes;

    /**
     * 사용자 메모
     */
    @Column(columnDefinition = "TEXT")
    private String userMemo;

    /**
     * AI가 추천한 장소인지 여부
     */
    @Column(nullable = false)
    @Builder.Default
    private Boolean isAiSuggested = false;

    /**
     * AI 코멘트 (일정에 대한 AI의 조언)
     */
    @Column(columnDefinition = "TEXT")
    private String aiComment;

    /**
     * 방문 상태
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private VisitStatus visitStatus = VisitStatus.PLANNED;

    /**
     * 실제 방문 일시 (다녀온 후 기록)
     */
    private LocalDateTime visitedAt;

    /**
     * 사용자 평점 (1.0 ~ 5.0)
     */
    private Float userRating;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public enum VisitStatus {
        PLANNED,   // 계획 중 (기본)
        VISITED,   // 방문 완료
        SKIPPED    // 건너뜀
    }

    // === 비즈니스 메서드 ===

    /**
     * 메모 수정
     */
    public void updateMemo(String userMemo) {
        this.userMemo = userMemo;
    }

    /**
     * 일정 정보 업데이트 (AI가 일정을 짠 후)
     */
    public void updateSchedule(Integer visitOrder, LocalTime arrivalTime,
                               Integer durationMinutes, String aiComment) {
        if (visitOrder != null) this.visitOrder = visitOrder;
        if (arrivalTime != null) this.arrivalTime = arrivalTime;
        if (durationMinutes != null) this.durationMinutes = durationMinutes;
        if (aiComment != null) this.aiComment = aiComment;
    }

    /**
     * 방문 순서만 업데이트 (드래그 앤 드롭)
     */
    public void updateVisitOrder(Integer visitOrder) {
        this.visitOrder = visitOrder;
    }

    /**
     * 방문 완료 처리
     */
    public void markAsVisited(LocalDateTime visitedAt, Float userRating, String userMemo) {
        this.visitStatus = VisitStatus.VISITED;
        this.visitedAt = visitedAt;
        if (userRating != null) {
            this.userRating = userRating;
        }
        if (userMemo != null) {
            this.userMemo = userMemo;
        }
    }

    /**
     * 평점 수정
     */
    public void updateRating(Float userRating) {
        this.userRating = userRating;
    }

    /**
     * 건너뛰기 처리
     */
    public void markAsSkipped() {
        this.visitStatus = VisitStatus.SKIPPED;
    }
}
