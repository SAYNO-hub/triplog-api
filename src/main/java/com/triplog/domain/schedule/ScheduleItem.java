package com.triplog.domain.schedule;

import com.triplog.domain.trip.Trip;
import com.triplog.domain.wishlist.Wishlist;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalTime;
import java.time.LocalDateTime;

@Entity
@Table(name = "schedule_items")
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
    @JoinColumn(name = "wishlist_id", nullable = false)
    private Wishlist wishlist;

    @Column(nullable = false)
    private Integer dayNumber; // 1, 2, 3일차

    @Column(nullable = false)
    private Integer visitOrder; // 당일 방문 순서

    private LocalTime arrivalTime; // 도착 시간

    private Integer durationMinutes; // 체류 시간 (분)

    @Column(columnDefinition = "TEXT")
    private String aiComment; // AI 코멘트

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public void updateSchedule(LocalTime arrivalTime, Integer durationMinutes, String aiComment) {
        if (arrivalTime != null) this.arrivalTime = arrivalTime;
        if (durationMinutes != null) this.durationMinutes = durationMinutes;
        if (aiComment != null) this.aiComment = aiComment;
    }
}
