package com.triplog.domain.wishlist;

import com.triplog.domain.place.Place;
import com.triplog.domain.place.PlaceService;
import com.triplog.domain.trip.Trip;
import com.triplog.domain.trip.TripRepository;
import com.triplog.dto.WishlistDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class WishlistService {

    private final WishlistRepository wishlistRepository;
    private final TripRepository tripRepository;
    private final PlaceService placeService;

    /**
     * 위시리스트 목록 조회 (필터링 지원)
     */
    public List<WishlistDto> getWishlists(Long tripId, String filter, Integer radius) {
        Trip trip = getTripById(tripId);

        List<Wishlist> wishlists = wishlistRepository.findByTripWithPlace(trip);

        // 필터링
        if ("nearby".equals(filter) && radius != null) {
            // TODO: 여행 목적지 좌표 기반 필터링
            // 현재는 전체 반환
        }

        return wishlists.stream()
            .map(WishlistDto::from)
            .collect(Collectors.toList());
    }

    /**
     * 위시리스트 그룹핑 (나라별, 도시별)
     */
    public Map<String, List<WishlistDto>> getWishlistsGrouped(Long tripId, String groupBy) {
        Trip trip = getTripById(tripId);
        List<Wishlist> wishlists = wishlistRepository.findByTripWithPlace(trip);

        if ("country".equals(groupBy)) {
            // 주소에서 나라 추출해서 그룹핑
            return wishlists.stream()
                .map(WishlistDto::from)
                .collect(Collectors.groupingBy(w -> extractCountry(w.getPlace().getAddress())));
        } else if ("city".equals(groupBy)) {
            // 주소에서 도시 추출해서 그룹핑
            return wishlists.stream()
                .map(WishlistDto::from)
                .collect(Collectors.groupingBy(w -> extractCity(w.getPlace().getAddress())));
        } else {
            // 기본: 여행별
            return Map.of(trip.getTitle(), wishlists.stream()
                .map(WishlistDto::from)
                .collect(Collectors.toList()));
        }
    }

    /**
     * 선택된 위시리스트만 조회 (AI 일정 생성용)
     */
    public List<WishlistDto> getSelectedWishlists(Long tripId, List<Long> wishlistIds) {
        Trip trip = getTripById(tripId);

        if (wishlistIds == null || wishlistIds.isEmpty()) {
            // ID가 없으면 전체 반환
            return getWishlists(tripId, null, null);
        }

        return wishlistIds.stream()
            .map(this::getWishlistById)
            .filter(w -> w.getTrip().getId().equals(tripId))
            .map(WishlistDto::from)
            .collect(Collectors.toList());
    }

    // Helper: 주소에서 나라 추출
    private String extractCountry(String address) {
        if (address == null) return "Unknown";

        // 간단한 로직: 마지막 단어를 나라로 간주
        String[] parts = address.split(",");
        if (parts.length > 0) {
            String lastPart = parts[parts.length - 1].trim();
            // "일본", "Japan", "대한민국" 등
            return lastPart;
        }
        return "Unknown";
    }

    // Helper: 주소에서 도시 추출
    private String extractCity(String address) {
        if (address == null) return "Unknown";

        // 간단한 로직: 첫 번째 부분을 도시로 간주
        String[] parts = address.split(",");
        if (parts.length > 0) {
            return parts[0].trim();
        }
        return "Unknown";
    }

    /**
     * 위시리스트 추가
     */
    @Transactional
    public WishlistDto addWishlist(Long tripId, WishlistDto.CreateRequest request) {
        Trip trip = getTripById(tripId);

        // Place 조회 또는 생성
        Place place;
        if (request.getPlaceId() != null) {
            place = placeService.getPlaceById(request.getPlaceId());
        } else if (request.getExternalPlaceId() != null) {
            place = placeService.getPlaceDetails(request.getExternalPlaceId());
        } else {
            throw new IllegalArgumentException("placeId 또는 externalPlaceId가 필요합니다");
        }

        // 중복 체크
        if (wishlistRepository.existsByTripAndPlace(trip, place)) {
            throw new IllegalStateException("이미 위시리스트에 추가된 장소입니다");
        }

        // 위시리스트 생성
        Wishlist wishlist = Wishlist.builder()
            .trip(trip)
            .place(place)
            .visitStatus(Wishlist.VisitStatus.WISHLIST)
            .isAiSuggested(false)
            .isUserSaved(false)
            .userMemo(request.getUserMemo())
            .build();

        Wishlist saved = wishlistRepository.save(wishlist);
        log.info("위시리스트 추가: tripId={}, placeId={}, placeName={}",
            tripId, place.getId(), place.getPlaceName());

        return WishlistDto.from(saved);
    }

    /**
     * 위시리스트 수정 (메모, 평점)
     */
    @Transactional
    public WishlistDto updateWishlist(Long tripId, Long wishlistId,
                                      WishlistDto.UpdateRequest request) {
        Wishlist wishlist = getWishlistById(wishlistId);

        // 권한 확인
        if (!wishlist.getTrip().getId().equals(tripId)) {
            throw new IllegalArgumentException("권한이 없습니다");
        }

        if (request.getUserMemo() != null) {
            wishlist.updateMemo(request.getUserMemo());
        }

        if (request.getUserRating() != null) {
            wishlist.updateRating(request.getUserRating());
        }

        log.info("위시리스트 수정: wishlistId={}", wishlistId);

        return WishlistDto.from(wishlist);
    }

    /**
     * 방문 완료 처리
     */
    @Transactional
    public WishlistDto markAsVisited(Long tripId, Long wishlistId,
                                     WishlistDto.MarkVisitedRequest request) {
        Wishlist wishlist = getWishlistById(wishlistId);

        // 권한 확인
        if (!wishlist.getTrip().getId().equals(tripId)) {
            throw new IllegalArgumentException("권한이 없습니다");
        }

        LocalDateTime visitedAt = request.getVisitedAt() != null ?
            request.getVisitedAt() : LocalDateTime.now();

        wishlist.markAsVisited(visitedAt, request.getUserRating(), request.getUserMemo());

        log.info("방문 완료 처리: wishlistId={}, placeName={}",
            wishlistId, wishlist.getPlace().getPlaceName());

        return WishlistDto.from(wishlist);
    }

    /**
     * 위시리스트 삭제
     */
    @Transactional
    public void deleteWishlist(Long tripId, Long wishlistId) {
        Wishlist wishlist = getWishlistById(wishlistId);

        // 권한 확인
        if (!wishlist.getTrip().getId().equals(tripId)) {
            throw new IllegalArgumentException("권한이 없습니다");
        }

        wishlistRepository.delete(wishlist);

        log.info("위시리스트 삭제: wishlistId={}, placeName={}",
            wishlistId, wishlist.getPlace().getPlaceName());
    }

    /**
     * AI 추천 위시리스트 저장
     */
    @Transactional
    public WishlistDto saveAiSuggestion(Long tripId, Long wishlistId) {
        Wishlist wishlist = getWishlistById(wishlistId);

        // 권한 확인
        if (!wishlist.getTrip().getId().equals(tripId)) {
            throw new IllegalArgumentException("권한이 없습니다");
        }

        if (!wishlist.getIsAiSuggested()) {
            throw new IllegalStateException("AI 추천 위시리스트가 아닙니다");
        }

        wishlist.saveAiSuggestion();

        log.info("AI 추천 위시리스트 저장: wishlistId={}", wishlistId);

        return WishlistDto.from(wishlist);
    }

    /**
     * 위시리스트 통계
     */
    public WishlistStats getWishlistStats(Long tripId) {
        Trip trip = getTripById(tripId);

        long total = wishlistRepository.countByTrip(trip);
        long visited = wishlistRepository.countByTripAndVisitStatus(
            trip, Wishlist.VisitStatus.VISITED);
        long wishlist = total - visited;

        return new WishlistStats(total, wishlist, visited);
    }

    // Helper methods
    private Trip getTripById(Long tripId) {
        return tripRepository.findById(tripId)
            .orElseThrow(() -> new IllegalArgumentException("여행을 찾을 수 없습니다: " + tripId));
    }

    private Wishlist getWishlistById(Long wishlistId) {
        return wishlistRepository.findById(wishlistId)
            .orElseThrow(() -> new IllegalArgumentException(
                "위시리스트를 찾을 수 없습니다: " + wishlistId));
    }

    // 통계 DTO
    public record WishlistStats(long total, long wishlist, long visited) {}
}
