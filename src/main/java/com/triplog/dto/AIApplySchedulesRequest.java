package com.triplog.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/**
 * AI 추천 일정 확정 요청 DTO
 *
 * 프론트엔드에서 AI가 추천한 일정을 실제 Schedule로 저장할 때 사용
 *
 * 두 가지 방식 지원:
 * 1. wishlistIds 직접 전달 (기존 방식)
 * 2. aiMessageId 전달 → 서버가 자동으로 structuredData에서 wishlistIds 추출 (신규)
 */
@Getter
@NoArgsConstructor
public class AIApplySchedulesRequest {

    /**
     * 일정 날짜
     */
    @NotNull(message = "일정 날짜는 필수입니다")
    private LocalDate travelDate;

    /**
     * 방식 1: 위시리스트 ID 목록 (visitOrder 순서대로)
     *
     * AI가 추천한 순서대로 wishlistId를 배열로 전달
     * 서버에서 wishlistId → placeId로 매핑하여 Schedule 생성
     *
     * aiMessageId와 함께 사용할 수 없음 (둘 중 하나만 필수)
     */
    private List<Long> wishlistIds;

    /**
     * 방식 2: AI 메시지 ID (신규)
     *
     * AI가 응답한 메시지의 ID를 전달하면
     * 서버가 해당 메시지의 structuredData에서 wishlistIds를 자동 추출
     *
     * wishlistIds와 함께 사용할 수 없음 (둘 중 하나만 필수)
     */
    private Long aiMessageId;
}
