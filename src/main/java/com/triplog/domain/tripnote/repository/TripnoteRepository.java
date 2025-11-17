package com.triplog.domain.tripnote.repository;

import com.triplog.domain.tripnote.model.Tripnote;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface TripnoteRepository extends JpaRepository<Tripnote, Long> {

    // 마이페이지: 내 노트 목록
    Page<Tripnote> findByUserIdOrderByTDateDesc(Long userId, Pageable pageable);

    // 상세: 내 노트 한 개 (본인 것만)
    Optional<Tripnote> findByIdAndUserId(Long id, Long userId);

    // 같은 여행/날짜에 이미 생성된 노트 있는지 확인
    // Optional<Tripnote> findByTripIdAndUserIdAndTDate(Long tripId, Long userId, LocalDate tDate);

    // ✅ AI 트립노트 생성 시 사용하는 메서드
    @Query("""
        select tn
        from Tripnote tn
        where tn.trip.id = :tripId
          and tn.user.id = :userId
          and tn.tDate = :tDate
        """)
    Optional<Tripnote> findByTripIdAndUserIdAndTDate(
            @Param("tripId") Long tripId,
            @Param("userId") Long userId,
            @Param("tDate") LocalDate tDate
    );
}