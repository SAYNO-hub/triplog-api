package com.triplog.dto;

import com.triplog.domain.wishlist.WishlistItem;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 위시리스트 상태 변경 요청 DTO
 *
 * BOOKMARKED → TODAY_SCHEDULE: 오늘 포함 선택
 * TODAY_SCHEDULE → BOOKMARKED: 오늘 포함 해제
 * 모든 상태 → ARCHIVED: 보관함으로 이동
 */
@Getter
@NoArgsConstructor
public class WishlistStatusUpdateRequest {

    /**
     * 변경할 상태
     * BOOKMARKED: 즐겨찾기
     * TODAY_SCHEDULE: 오늘의 일정 (AI 추천 대상)
     * ARCHIVED: 보관함
     */
    @NotNull(message = "상태는 필수입니다")
    private WishlistItem.Status status;
}
