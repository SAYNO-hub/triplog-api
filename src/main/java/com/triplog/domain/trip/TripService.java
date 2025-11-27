package com.triplog.domain.trip;

import com.triplog.domain.user.model.User;
import com.triplog.domain.user.repository.UserRepository;
import com.triplog.dto.TripCreateRequest;
import com.triplog.dto.TripUpdateRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TripService {

    private final TripRepository tripRepository;
    private final UserRepository userRepository;

    /**
     * 여행 생성
     */
    @Transactional
    public Trip createTrip(Long userId, TripCreateRequest request) {
        User user = getUserById(userId);

        Trip trip = Trip.builder()
            .user(user)
            .title(request.getTitle())
            .destination(request.getDestination() != null ? request.getDestination() : "") // AI 추천 및 위치 필터링용 (선택사항)
            .travelDate(request.getTravelDate())
            .travelStyle(Trip.TravelStyle.MODERATE) // 기본값
            .isPublic(false) // 기본값
            .status(Trip.Status.PLANNING) // 기본값
            .build();

        return tripRepository.save(trip);
    }

    /**
     * 내 여행 목록 조회
     */
    public List<Trip> getMyTrips(Long userId) {
        User user = getUserById(userId);
        return tripRepository.findByUserOrderByCreatedAtDesc(user);
    }

    /**
     * 여행 상세 조회
     */
    public Trip getTripById(Long tripId) {
        return tripRepository.findById(tripId)
            .orElseThrow(() -> new IllegalArgumentException("여행을 찾을 수 없습니다: " + tripId));
    }

    /**
     * 여행 수정
     */
    @Transactional
    public Trip updateTrip(Long tripId, Long userId, TripUpdateRequest request) {
        Trip trip = getTripById(tripId);

        // 권한 확인
        if (!trip.getUser().getId().equals(userId)) {
            throw new IllegalStateException("여행을 수정할 권한이 없습니다");
        }

        // 기본 정보 업데이트
        trip.updateTrip(
            request.getTitle(),
            request.getDestination(),
            request.getTravelDate(),
            null  // travelStyle은 여기서 수정하지 않음
        );

        return trip;
    }

    /**
     * 여행 삭제
     */
    @Transactional
    public void deleteTrip(Long tripId, Long userId) {
        Trip trip = getTripById(tripId);

        // 권한 확인
        if (!trip.getUser().getId().equals(userId)) {
            throw new IllegalStateException("여행을 삭제할 권한이 없습니다");
        }

        tripRepository.delete(trip);
    }

    // Helper methods

    private User getUserById(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다: " + userId));
    }
}
