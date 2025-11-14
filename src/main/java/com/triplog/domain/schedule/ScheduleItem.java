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

    @Column(columnDefinition = "TEXT")
    private String userMemo;

    @Column(columnDefinition = "TEXT")
    private String aiComment;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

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
}
