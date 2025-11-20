package com.triplog.domain.tripnote.model;

public enum TripnoteStatus {
    DRAFT,      // 빈 초안 상태 (AI 생성 전 / 편집전)
    GENERATED,  // AI가 본문 생성 완료
    EDITED      // 사용자가 직접 수정한 상태 (선택)
}