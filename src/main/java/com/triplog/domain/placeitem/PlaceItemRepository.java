package com.triplog.domain.placeitem;

import com.triplog.domain.place.Place;
import com.triplog.domain.trip.Trip;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlaceItemRepository extends JpaRepository<PlaceItem, Long> {

    /**
     * 여행의 모든 장소 조회
     */
    List<PlaceItem> findByTrip(Trip trip);

    /**
     * 방문 순서대로 조회
     * visitOrder가 null인 것은 뒤로 정렬
     */
    @Query("SELECT p FROM PlaceItem p WHERE p.trip = :trip " +
           "ORDER BY CASE WHEN p.visitOrder IS NULL THEN 1 ELSE 0 END, p.visitOrder ASC")
    List<PlaceItem> findByTripOrderByVisitOrder(@Param("trip") Trip trip);

    /**
     * 장소 정보와 함께 조회 (JOIN FETCH로 N+1 방지)
     */
    @Query("SELECT p FROM PlaceItem p JOIN FETCH p.place " +
           "WHERE p.trip = :trip " +
           "ORDER BY CASE WHEN p.visitOrder IS NULL THEN 1 ELSE 0 END, p.visitOrder ASC")
    List<PlaceItem> findByTripWithPlace(@Param("trip") Trip trip);

    /**
     * 방문 상태별 조회
     */
    List<PlaceItem> findByTripAndVisitStatus(Trip trip, PlaceItem.VisitStatus visitStatus);

    /**
     * 방문 상태별 조회 (장소 정보 포함)
     */
    @Query("SELECT p FROM PlaceItem p JOIN FETCH p.place " +
           "WHERE p.trip = :trip AND p.visitStatus = :status " +
           "ORDER BY CASE WHEN p.visitOrder IS NULL THEN 1 ELSE 0 END, p.visitOrder ASC")
    List<PlaceItem> findByTripAndVisitStatusWithPlace(
        @Param("trip") Trip trip,
        @Param("status") PlaceItem.VisitStatus status
    );

    /**
     * 특정 여행에 특정 장소가 이미 있는지 확인
     */
    boolean existsByTripAndPlace(Trip trip, Place place);

    /**
     * 특정 여행의 특정 장소 조회
     */
    Optional<PlaceItem> findByTripAndPlace(Trip trip, Place place);

    /**
     * AI가 추천한 장소만 조회
     */
    List<PlaceItem> findByTripAndIsAiSuggested(Trip trip, Boolean isAiSuggested);

    /**
     * 일정이 확정된 장소만 조회 (visitOrder가 있는 것)
     */
    @Query("SELECT p FROM PlaceItem p JOIN FETCH p.place " +
           "WHERE p.trip = :trip AND p.visitOrder IS NOT NULL " +
           "ORDER BY p.visitOrder ASC")
    List<PlaceItem> findScheduledItems(@Param("trip") Trip trip);

    /**
     * 전체 장소 개수
     */
    long countByTrip(Trip trip);

    /**
     * 방문 상태별 개수
     */
    long countByTripAndVisitStatus(Trip trip, PlaceItem.VisitStatus visitStatus);

    /**
     * 일정이 확정된 장소 개수 (visitOrder가 있는 것)
     */
    @Query("SELECT COUNT(p) FROM PlaceItem p WHERE p.trip = :trip AND p.visitOrder IS NOT NULL")
    long countScheduledItems(@Param("trip") Trip trip);

    /**
     * 여행의 모든 장소 삭제
     */
    void deleteByTrip(Trip trip);

    /**
     * 가장 큰 visitOrder 값 조회 (다음 순서 계산용)
     */
    @Query("SELECT MAX(p.visitOrder) FROM PlaceItem p WHERE p.trip = :trip")
    Optional<Integer> findMaxVisitOrderByTrip(@Param("trip") Trip trip);
}
