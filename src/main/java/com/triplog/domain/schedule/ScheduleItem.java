package com.triplog.domain.schedule;

import com.triplog.domain.place.Place;
import com.triplog.domain.trip.Trip;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(
    name = "schedule_items",
    uniqueConstraints = @UniqueConstraint(columnNames = {"trip_id", "visit_order"}),
    indexes = @Index(name = "idx_trip_visit_order", columnList = "trip_id, visit_order")
)
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class ScheduleItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "place_id", nullable = false)
    private Place place;

    @Column(nullable = false)
    private Integer visitOrder;

    private LocalTime arrivalTime;

    private Integer durationMinutes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private VisitStatus status = VisitStatus.PLANNED;

    private LocalDateTime visitedAt;

    private Float userRating;

    @Column(columnDefinition = "TEXT")
    private String userMemo;

    @Column(columnDefinition = "TEXT")
    private String aiComment;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public enum VisitStatus {
        PLANNED,   // 방문 예정
        VISITED,   // 방문 완료
        SKIPPED    // 건너뜀
    }

    // 방문 순서 변경
    public void updateVisitOrder(Integer visitOrder) {
        this.visitOrder = visitOrder;
    }

    // 시간 정보 업데이트
    public void updateTimeInfo(LocalTime arrivalTime, Integer durationMinutes) {
        this.arrivalTime = arrivalTime;
        this.durationMinutes = durationMinutes;
    }

    // 메모 업데이트
    public void updateMemo(String memo) {
        this.userMemo = memo;
    }

    // 방문 완료 처리
    public void markAsVisited(Float rating, String memo) {
        this.status = VisitStatus.VISITED;
        this.visitedAt = LocalDateTime.now();
        this.userRating = rating;
        if (memo != null) {
            this.userMemo = memo;
        }
    }

    // 건너뛰기 처리
    public void markAsSkipped() {
        this.status = VisitStatus.SKIPPED;
    }

    // 계획 상태로 되돌리기
    public void resetToPlanned() {
        this.status = VisitStatus.PLANNED;
        this.visitedAt = null;
        this.userRating = null;
    }
}
