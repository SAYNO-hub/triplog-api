package com.triplog.domain.wishlist;

import com.triplog.domain.place.Place;
import com.triplog.domain.trip.Trip;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "wishlists", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"trip_id", "place_id"})
})
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class Wishlist {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "place_id", nullable = false)
    private Place place;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private VisitStatus visitStatus = VisitStatus.WISHLIST;

    @Column(nullable = false)
    @Builder.Default
    private Boolean isAiSuggested = false;

    @Column(nullable = false)
    @Builder.Default
    private Boolean isUserSaved = false;

    @Column(columnDefinition = "TEXT")
    private String userMemo;

    private LocalDateTime visitedAt;

    private Float userRating; // 1.0 ~ 5.0

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public enum VisitStatus {
        WISHLIST,  // 가고 싶은 곳
        VISITED    // 다녀온 곳
    }

    public void updateMemo(String userMemo) {
        this.userMemo = userMemo;
    }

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

    public void saveAiSuggestion() {
        this.isUserSaved = true;
    }

    public void updateRating(Float userRating) {
        this.userRating = userRating;
    }
}
