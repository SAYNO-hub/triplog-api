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

    @Column(nullable = false)
    @Builder.Default
    private Boolean isSelectedForToday = false;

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

    // 오늘 포함 선택
    public void selectForToday() {
        this.isSelectedForToday = true;
    }

    // 오늘 포함 선택 해제
    public void unselectForToday() {
        this.isSelectedForToday = false;
    }

    // 일정에 추가됨
    public void markAsScheduled() {
        this.isScheduled = true;
        this.isSelectedForToday = false; // 일정 확정되면 선택 해제
    }

    // 일정에서 제거됨
    public void unmarkAsScheduled() {
        this.isScheduled = false;
    }
}
