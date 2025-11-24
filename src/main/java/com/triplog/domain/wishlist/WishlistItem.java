package com.triplog.domain.wishlist;

import com.triplog.domain.place.Place;
import com.triplog.domain.trip.Trip;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "wishlist_items",
    uniqueConstraints = @UniqueConstraint(columnNames = {"trip_id", "place_id"})
)
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class WishlistItem {

    /**
     * 위시리스트 아이템 상태
     *
     * BOOKMARKED: 위시리스트에 저장된 기본 상태 (즐겨찾기)
     * TODAY_SCHEDULE: 오늘 여행 일정에 포함하고 싶은 항목으로 선택한 상태 (AI에게 전달됨)
     * ARCHIVED: 보관함 (더 이상 사용하지 않는 항목, 일정 확정 후 이동)
     */
    public enum Status {
        BOOKMARKED,      // 즐겨찾기 (1차 담기) - 위시리스트 추가 시 기본값
        TODAY_SCHEDULE,  // 오늘의 일정 (2차 선택) - AI 추천 대상
        ARCHIVED         // 보관함 (삭제/완료 처리)
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "place_id", nullable = false)
    private Place place;

    @Column(columnDefinition = "TEXT")
    private String userMemo;

    @Column(nullable = false)
    @Builder.Default
    private Boolean isAiSuggested = false;

    /**
     * 위시리스트 아이템 상태
     * 기본값: BOOKMARKED (위시리스트에 추가된 상태)
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private Status status = Status.BOOKMARKED;

    /**
     * 실제 Schedule 엔티티에 추가되어 확정된 일정인지 여부
     * AI 추천 후 사용자가 확정하면 true로 변경
     */
    @Column(nullable = false)
    @Builder.Default
    private Boolean isScheduled = false;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // 메모 업데이트
    public void updateMemo(String memo) {
        this.userMemo = memo;
    }

    /**
     * 상태 변경
     */
    public void updateStatus(Status newStatus) {
        this.status = newStatus;
    }

    /**
     * 오늘 포함 선택 - BOOKMARKED → TODAY_SCHEDULE
     */
    public void selectForToday() {
        this.status = Status.TODAY_SCHEDULE;
    }

    /**
     * 오늘 포함 선택 해제 - TODAY_SCHEDULE → BOOKMARKED
     */
    public void unselectForToday() {
        this.status = Status.BOOKMARKED;
    }

    /**
     * 보관함으로 이동
     */
    public void archive() {
        this.status = Status.ARCHIVED;
    }

    /**
     * 일정에 추가됨 (AI 추천 후 사용자가 확정)
     * isScheduled = true로 변경하고, 상태를 ARCHIVED로 이동
     */
    public void markAsScheduled() {
        this.isScheduled = true;
        this.status = Status.ARCHIVED; // 일정 확정되면 보관함으로 이동
    }

    /**
     * 일정에서 제거됨
     * isScheduled = false로 변경하고, 상태를 BOOKMARKED로 되돌림
     */
    public void unmarkAsScheduled() {
        this.isScheduled = false;
        this.status = Status.BOOKMARKED; // 일정 제거되면 다시 북마크 상태로
    }
}
