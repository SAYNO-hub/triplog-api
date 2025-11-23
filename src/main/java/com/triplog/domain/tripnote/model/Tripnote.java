package com.triplog.domain.tripnote.model;

import com.triplog.domain.trip.Trip;
import com.triplog.domain.user.model.User;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "ai_tripnotes")
public class Tripnote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;    // = noteId

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "t_date", nullable = false)
    private LocalDate travelDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TripnoteStatus status;

    @Column(columnDefinition = "TEXT")
    private String content;         // AI가 만든 텍스트

    @Column(columnDefinition = "json")
    private String rawJson;         // AI 원본응답 문자열(JSON)

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public static Tripnote createDraft(Trip trip) {
        return Tripnote.builder()
                .user(trip.getUser())
                .trip(trip)
                .travelDate(trip.getTravelDate())   // 실제 필드명으로 변경
                .content(null)
                .status(TripnoteStatus.DRAFT)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    // === 도메인 메서드 ===
    public void complete(String content, String rawJson) {
        this.content = content;
        this.rawJson = rawJson;
        this.status = TripnoteStatus.GENERATED;
    }

    public boolean isOwner(Long userId) {
        return user != null && user.getId().equals(userId);
    }

    public void updateContent(String content) {
        this.content = content;

        if (this.status == TripnoteStatus.GENERATED) {
            this.status = TripnoteStatus.EDITED;
        }
        // DRAFT 상태에서 수정하는 경우엔 그대로 두고 싶다면 else 생략
    }

    public void updateTravelDate(LocalDate travelDate) {
        this.travelDate = travelDate;
    }
}