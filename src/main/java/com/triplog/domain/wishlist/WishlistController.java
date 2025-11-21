package com.triplog.domain.wishlist;

import com.triplog.dto.WishlistAddRequest;
import com.triplog.dto.WishlistResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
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
            - status 필터로 일정 미확정(UNSET) / 일정 확정(SCHEDULED) 구분 가능
            - 각 항목에는 장소 정보(이름, 주소, 이미지 등)가 포함됩니다
            - 지도 마커로 표시할 수 있습니다

            **쿼리 파라미터:**
            - status (선택): "UNSET" (일정 미확정) 또는 "SCHEDULED" (일정 확정)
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
                            "wishlistId": 111,
                            "status": "UNSET",
                            "place": {
                              "placeId": 100,
                              "placeName": "제주오설록 티뮤지엄",
                              "address": "제주 서귀포시 안덕면 신화역사로 15",
                              "imageUrl": "https://example.com/image.jpg"
                            },
                            "createdAt": "2025-10-01T10:00:00"
                          },
                          {
                            "wishlistId": 112,
                            "status": "SCHEDULED",
                            "place": {
                              "placeId": 101,
                              "placeName": "성산일출봉",
                              "address": "제주 서귀포시 성산읍 성산리",
                              "imageUrl": "https://example.com/image2.jpg"
                            },
                            "createdAt": "2025-10-01T11:00:00"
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
            - status는 기본적으로 "UNSET" (일정 미확정) 상태로 생성됩니다
            - 나중에 AI 플래너로 일정을 확정하면 "SCHEDULED"로 변경됩니다
            """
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
                          "wishlistId": 111,
                          "tripId": 456,
                          "placeId": 100,
                          "status": "UNSET",
                          "createdAt": "2025-10-01T10:00:00"
                        }
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "400", description = "잘못된 요청 (placeId 누락)"),
        @ApiResponse(responseCode = "404", description = "여행 또는 장소를 찾을 수 없음")
    })
    @PostMapping
    public ResponseEntity<WishlistResponseDto> addWishlistItem(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "위시리스트 추가 정보", required = true) @Valid @RequestBody WishlistAddRequest request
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
}
