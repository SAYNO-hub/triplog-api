package com.triplog.domain.wishlist;

import com.triplog.dto.WishlistAddRequest;
import com.triplog.dto.WishlistResponseDto;
import com.triplog.dto.WishlistStatusUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/trips/{tripId}/wishlist")
@RequiredArgsConstructor
@Tag(
        name = "Wishlist",
        description = "위시리스트 조회 · 추가 · 삭제 API"
)
public class WishlistController {

    private final WishlistService wishlistService;

    /**
     * 위시리스트 조회
     * GET /api/trips/{tripId}/wishlist
     */
    @Operation(
        summary = "해당 여행의 위시리스트 전체 조회",
        description = """
            특정 여행의 모든 위시리스트 항목을 조회합니다.

            **지도/AI플래너 왼쪽 목록 표시**
            - 여행에 추가된 모든 위시리스트 장소를 가져옵니다
            - 각 항목에는 장소 정보(이름, 주소, 이미지 등)가 포함됩니다
            - 지도 마커로 표시할 수 있습니다

            **2-stage wishlist 시스템:**
            - BOOKMARKED: 위시리스트에 저장된 기본 상태
            - TODAY_SCHEDULE: 오늘 여행에 포함하고 싶은 항목 (AI 추천 대상)
            - ARCHIVED: 보관함으로 이동된 항목
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "위시리스트 조회 성공",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        [
                          {
                            "wishlistId": 8,
                            "tripId": 1,
                            "status": "TODAY_SCHEDULE",
                            "place": {
                              "placeId": "107",
                              "kakaoPlaceId": "7913306",
                              "name": "해운대해수욕장",
                              "category": "해수욕장,해변",
                              "address": "부산 해운대구 우동",
                              "lat": 35.1585232,
                              "lng": 129.1598547,
                              "imageUrl": null,
                              "phone": "051-749-7612"
                            },
                            "createdAt": "2025-11-20T22:36:32.291671"
                          },
                          {
                            "wishlistId": 2,
                            "tripId": 1,
                            "status": "BOOKMARKED",
                            "place": {
                              "placeId": "101",
                              "kakaoPlaceId": "kakao-101",
                              "name": "성산일출봉",
                              "category": "관광지",
                              "address": "제주 서귀포시 성산읍 일출로 284-12",
                              "lat": 33.4583,
                              "lng": 126.9417,
                              "imageUrl": null,
                              "phone": null
                            },
                            "createdAt": "2025-11-13T11:46:23.22092"
                          },
                          {
                            "wishlistId": 1,
                            "tripId": 1,
                            "status": "ARCHIVED",
                            "place": {
                              "placeId": "100",
                              "kakaoPlaceId": "kakao-100",
                              "name": "제주국제공항",
                              "category": "공항",
                              "address": "제주 제주시 공항로 2",
                              "lat": 33.5067,
                              "lng": 126.4927,
                              "imageUrl": null,
                              "phone": null
                            },
                            "createdAt": "2025-11-13T11:26:46.495154"
                          }
                        ]
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "404", description = "여행을 찾을 수 없음")
    })
    @GetMapping
    public ResponseEntity<List<WishlistResponseDto>> getWishlistItems(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId
    ) {
        log.info("위시리스트 조회: tripId={}", tripId);

        List<WishlistItem> items = wishlistService.getWishlistItems(tripId, null);

        List<WishlistResponseDto> response = items.stream()
            .map(WishlistResponseDto::from)
            .collect(Collectors.toList());

        return ResponseEntity.ok(response);
    }

    /**
     * 위시리스트 추가
     * POST /api/trips/{tripId}/wishlist
     */
    @Operation(
        summary = "위시리스트에 장소 추가 (찜하기)",
        description = """
            여행 위시리스트에 새로운 장소를 추가합니다.

            **지도 마커 추가 기능**
            - 장소 검색 결과에서 마음에 드는 장소를 선택하여 위시리스트에 추가합니다
            - 추가된 장소는 지도에 마커로 표시됩니다
            - status는 기본적으로 "BOOKMARKED" (즐겨찾기) 상태로 생성됩니다
            - 나중에 오늘 일정에 포함하려면 "TODAY_SCHEDULE"로 변경합니다
            """,
        requestBody = @RequestBody(
            description = "추가할 장소 정보",
            required = true,
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    name = "장소 추가 예시",
                    value = """
                        {
                          "kakaoPlaceId": "7913306",
                          "name": "해운대해수욕장",
                          "category": "해수욕장,해변",
                          "address": "부산 해운대구 우동",
                          "lat": 35.1585232,
                          "lng": 129.1598547,
                          "imageUrl": null,
                          "phone": "051-749-7612"
                        }
                        """
                )
            )
        )
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "201",
            description = "위시리스트 항목이 성공적으로 추가됨",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        {
                          "wishlistId": 15,
                          "tripId": 1,
                          "status": "BOOKMARKED",
                          "place": {
                            "placeId": "115",
                            "kakaoPlaceId": "7913306",
                            "name": "해운대해수욕장",
                            "category": "해수욕장,해변",
                            "address": "부산 해운대구 우동",
                            "lat": 35.1585232,
                            "lng": 129.1598547,
                            "imageUrl": null,
                            "phone": "051-749-7612"
                          },
                          "createdAt": "2025-11-23T14:30:00"
                        }
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "400", description = "잘못된 요청 (필수 필드 누락)"),
        @ApiResponse(responseCode = "404", description = "여행을 찾을 수 없음")
    })
    @PostMapping
    public ResponseEntity<WishlistResponseDto> addWishlistItem(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Valid @org.springframework.web.bind.annotation.RequestBody WishlistAddRequest request
    ) {
        log.info("위시리스트 추가: tripId={}, request={}", tripId, request);

        WishlistItem item = wishlistService.addWishlistItem(
            tripId,
            request.getKakaoPlaceId(),
            request.getName(),
            request.getCategory(),
            request.getAddress(),
            request.getLat(),
            request.getLng(),
            request.getImageUrl(),
            request.getPhone()
        );

        WishlistResponseDto response = WishlistResponseDto.from(item);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * 위시리스트 삭제
     * DELETE /api/trips/{tripId}/wishlist/{wishlistId}
     */
    @Operation(
        summary = "위시리스트에서 장소 삭제 (찜 취소)",
        description = """
            위시리스트에서 특정 장소를 삭제합니다.

            **마커 삭제 기능**
            - 위시리스트에 추가했던 장소를 제거합니다
            - 지도에 표시된 마커도 함께 제거됩니다
            - 이미 일정(Schedule)에 추가된 장소라면, 일정은 유지되고 위시리스트에서만 제거됩니다
            """
    )
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "위시리스트 항목이 성공적으로 삭제됨 (응답 본문 없음)"),
        @ApiResponse(responseCode = "404", description = "위시리스트 항목을 찾을 수 없음")
    })
    @DeleteMapping("/{wishlistId}")
    public ResponseEntity<Void> removeWishlistItem(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "위시리스트 항목 ID", required = true) @PathVariable Long wishlistId
    ) {
        log.info("위시리스트 삭제: tripId={}, wishlistId={}", tripId, wishlistId);

        wishlistService.removeWishlistItem(wishlistId);

        return ResponseEntity.noContent().build();
    }

    /**
     * 위시리스트 상태 변경
     * PATCH /api/trips/{tripId}/wishlist/{wishlistId}/status
     */
    @Operation(
        summary = "위시리스트 상태 변경",
        description = """
            위시리스트 항목의 상태를 변경합니다.

            **상태 전환:**
            - BOOKMARKED → TODAY_SCHEDULE: 오늘 포함 선택 (AI 추천 대상으로 지정)
            - TODAY_SCHEDULE → BOOKMARKED: 오늘 포함 해제
            - 모든 상태 → ARCHIVED: 보관함으로 이동

            **2-stage wishlist 시스템:**
            1. BOOKMARKED: 위시리스트에 저장된 기본 상태 (즐겨찾기)
            2. TODAY_SCHEDULE: 오늘 여행 일정에 포함하고 싶은 항목 (AI가 이 항목들만 사용하여 일정 추천)
            3. ARCHIVED: 보관함 (더 이상 사용하지 않는 항목)
            """,
        requestBody = @RequestBody(
            description = "변경할 상태 정보",
            required = true,
            content = @Content(
                mediaType = "application/json",
                examples = {
                    @ExampleObject(
                        name = "오늘 일정에 추가",
                        description = "BOOKMARKED → TODAY_SCHEDULE",
                        value = """
                            {
                              "status": "TODAY_SCHEDULE"
                            }
                            """
                    ),
                    @ExampleObject(
                        name = "보관함으로 이동",
                        description = "모든 상태 → ARCHIVED",
                        value = """
                            {
                              "status": "ARCHIVED"
                            }
                            """
                    ),
                    @ExampleObject(
                        name = "즐겨찾기로 복원",
                        description = "ARCHIVED → BOOKMARKED",
                        value = """
                            {
                              "status": "BOOKMARKED"
                            }
                            """
                    )
                }
            )
        )
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "상태 변경 성공",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        {
                          "wishlistId": 8,
                          "tripId": 1,
                          "status": "TODAY_SCHEDULE",
                          "place": {
                            "placeId": "107",
                            "kakaoPlaceId": "7913306",
                            "name": "해운대해수욕장",
                            "category": "해수욕장,해변",
                            "address": "부산 해운대구 우동",
                            "lat": 35.1585232,
                            "lng": 129.1598547,
                            "imageUrl": null,
                            "phone": "051-749-7612"
                          },
                          "createdAt": "2025-11-20T22:36:32.291671"
                        }
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "400", description = "잘못된 요청 (유효하지 않은 상태 값)"),
        @ApiResponse(responseCode = "404", description = "위시리스트 항목을 찾을 수 없음")
    })
    @PatchMapping("/{wishlistId}/status")
    public ResponseEntity<WishlistResponseDto> updateWishlistStatus(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "위시리스트 항목 ID", required = true) @PathVariable Long wishlistId,
        @Valid @org.springframework.web.bind.annotation.RequestBody WishlistStatusUpdateRequest request
    ) {
        log.info("위시리스트 상태 변경: tripId={}, wishlistId={}, newStatus={}",
                tripId, wishlistId, request.getStatus());

        WishlistItem updatedItem = wishlistService.updateStatus(wishlistId, request.getStatus());
        WishlistResponseDto response = WishlistResponseDto.from(updatedItem);

        return ResponseEntity.ok(response);
    }

    /**
     * 위시리스트 메모 수정
     * PATCH /api/trips/{tripId}/wishlist/{wishlistId}/memo
     */
    @Operation(
        summary = "위시리스트 메모 수정",
        description = "위시리스트 항목의 메모를 수정합니다."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "메모 수정 성공"),
        @ApiResponse(responseCode = "404", description = "위시리스트 항목을 찾을 수 없음")
    })
    @PatchMapping("/{wishlistId}/memo")
    public ResponseEntity<WishlistResponseDto> updateMemo(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "위시리스트 항목 ID", required = true) @PathVariable Long wishlistId,
        @org.springframework.web.bind.annotation.RequestBody java.util.Map<String, String> request
    ) {
        log.info("위시리스트 메모 수정: tripId={}, wishlistId={}", tripId, wishlistId);

        String memo = request.get("memo");
        WishlistItem updatedItem = wishlistService.updateMemo(wishlistId, memo);
        WishlistResponseDto response = WishlistResponseDto.from(updatedItem);

        return ResponseEntity.ok(response);
    }

    /**
     * 위시리스트 통계 조회
     * GET /api/trips/{tripId}/wishlist/stats
     */
    @Operation(
        summary = "위시리스트 통계 조회",
        description = "위시리스트의 전체, 일정 추가됨, 미추가 개수를 조회합니다."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "통계 조회 성공"),
        @ApiResponse(responseCode = "404", description = "여행을 찾을 수 없음")
    })
    @GetMapping("/stats")
    public ResponseEntity<java.util.Map<String, Object>> getWishlistStats(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId
    ) {
        log.info("위시리스트 통계 조회: tripId={}", tripId);

        java.util.Map<String, Object> stats = wishlistService.getWishlistStats(tripId);

        return ResponseEntity.ok(stats);
    }
}
