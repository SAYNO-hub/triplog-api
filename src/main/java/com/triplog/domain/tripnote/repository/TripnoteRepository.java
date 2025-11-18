package com.triplog.domain.tripnote.repository;

import com.triplog.domain.tripnote.model.Tripnote;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TripnoteRepository extends JpaRepository<Tripnote, Long> {

    Page<Tripnote> findByUserId(Long userId, Pageable pageable);

    Optional<Tripnote> findByUserIdAndId(Long userId, Long id);

    // 이미 해당 날짜의 노트가 있는지 확인 (있으면 재생성 대신 그 노트에 덮어쓰기 or 그대로 반환)
//    @Query("""
//        select tn
//        from Tripnote tn
//        where tn.trip.id = :tripId
//          and tn.user.id = :userId
//          and tn.tDate = :tDate
//        """)
//    Optional<Tripnote> findByTripIdAndUserIdAndTDate(
//            @Param("tripId") Long tripId,
//            @Param("userId") Long userId,
//            @Param("tDate") LocalDate tDate
//    );
}