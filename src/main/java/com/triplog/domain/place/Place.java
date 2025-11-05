package com.triplog.domain.place;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "places")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class Place {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String externalPlaceId; // Google Place ID or Kakao Place ID

    @Column(nullable = false)
    private String placeName;

    @Column(columnDefinition = "TEXT")
    private String address;

    @Column(precision = 10, scale = 7, nullable = false)
    private BigDecimal latitude;

    @Column(precision = 10, scale = 7, nullable = false)
    private BigDecimal longitude;

    private String category; // 관광지, 맛집, 카페, etc.

    private String phone;

    private Float rating; // 0.0 ~ 5.0

    @Column(columnDefinition = "TEXT")
    private String photoUrl; // 대표 사진 URL

    @Column(columnDefinition = "TEXT")
    private String openingHours; // 영업 시간 (간단한 텍스트로 저장)

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public void updatePlaceInfo(String placeName, String address, String phone,
                                Float rating, String photoUrl, String openingHours) {
        if (placeName != null) this.placeName = placeName;
        if (address != null) this.address = address;
        if (phone != null) this.phone = phone;
        if (rating != null) this.rating = rating;
        if (photoUrl != null) this.photoUrl = photoUrl;
        if (openingHours != null) this.openingHours = openingHours;
    }
}
