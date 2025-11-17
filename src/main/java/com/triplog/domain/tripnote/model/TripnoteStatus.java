package com.triplog.domain.tripnote.model;

public enum TripnoteStatus {
    PENDING, // AI 생성 중 (비동기까지 고려한 상태)
    DONE,    // 생성 완료
    FAILED   // 생성 실패
}