package com.triplog.domain.trip;

import com.triplog.domain.user.User;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "trips")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class Trip {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String destination;

    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private Status status = Status.PLANNING;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private TravelStyle travelStyle = TravelStyle.MODERATE;

    @Column(nullable = false)
    @Builder.Default
    private Boolean isPublic = false;

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public enum Status {
        PLANNING, ONGOING, COMPLETED
    }

    public enum TravelStyle {
        RELAXED,   // 널널하게 (하루 3-4곳)
        MODERATE,  // 보통 (하루 5-6곳)
        PACKED     // 빡빡하게 (하루 7-8곳)
    }

    public void updateTrip(String title, String destination, LocalDate startDate,
                          LocalDate endDate, TravelStyle travelStyle) {
        if (title != null) this.title = title;
        if (destination != null) this.destination = destination;
        if (startDate != null) this.startDate = startDate;
        if (endDate != null) this.endDate = endDate;
        if (travelStyle != null) this.travelStyle = travelStyle;
    }

    public void updateStatus(Status status) {
        this.status = status;
    }

    public void updateVisibility(Boolean isPublic) {
        this.isPublic = isPublic;
    }
}
