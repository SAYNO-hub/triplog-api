package com.triplog.util;

import com.triplog.external.OpenAIClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 사용자 메시지에서 지역명을 추출하는 유틸리티
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LocationExtractor {

    private final OpenAIClient openAIClient;

    // 주요 도시 이름 패턴 (KoreanCities와 동기화)
    private static final Pattern LOCATION_PATTERN = Pattern.compile(
        "(서울|부산|인천|대구|대전|광주|울산|세종|" +
        "제주도?|서귀포|" +
        "수원|성남|고양|용인|화성|평택|파주|안양|" +
        "춘천|강릉|속초|원주|동해|" +
        "청주|천안|아산|공주|보령|" +
        "전주|군산|익산|목포|여수|순천|" +
        "포항|경주|안동|구미|창원|진주|통영|거제)"
    );

    /**
     * 사용자 메시지에서 지역명을 추출합니다.
     * 1차: 정규식 패턴 매칭
     * 2차: AI를 사용한 지역명 추출 (정규식 실패 시)
     *
     * @param message 사용자 메시지
     * @return 추출된 지역명 (실패 시 null)
     */
    public String extract(String message) {
        if (message == null || message.trim().isEmpty()) {
            return null;
        }

        // 1차: 정규식으로 지역명 추출
        String location = extractByPattern(message);
        if (location != null) {
            log.info("정규식으로 지역명 추출 성공: message=\"{}\", location={}", message, location);
            return location;
        }

        // 2차: AI를 사용한 지역명 추출
        location = extractByAI(message);
        if (location != null) {
            log.info("AI로 지역명 추출 성공: message=\"{}\", location={}", message, location);
            return location;
        }

        log.warn("지역명 추출 실패: message=\"{}\"", message);
        return null;
    }

    /**
     * 정규식 패턴으로 지역명 추출
     */
    private String extractByPattern(String message) {
        Matcher matcher = LOCATION_PATTERN.matcher(message);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }

    /**
     * AI를 사용한 지역명 추출
     */
    private String extractByAI(String message) {
        try {
            String systemPrompt = """
                사용자 메시지에서 여행 지역명을 추출하세요.

                - 도시 이름만 추출 (예: "서울", "부산", "제주도")
                - 지역명이 없으면 "없음" 반환
                - 다른 텍스트 없이 지역명만 반환

                예시:
                - "제주도 일정 짜줘" → "제주도"
                - "부산 여행 계획" → "부산"
                - "일정 추천해줘" → "없음"
                """;

            String userPrompt = "사용자 메시지: \"" + message + "\"";

            String aiResponse = openAIClient.chatCompletion(systemPrompt, userPrompt);

            if (aiResponse == null || aiResponse.trim().isEmpty() ||
                "없음".equals(aiResponse.trim())) {
                return null;
            }

            // AI 응답 정제 (따옴표, 공백 제거)
            String cleanedResponse = aiResponse.trim()
                    .replaceAll("^\"|\"$", "")  // 앞뒤 따옴표 제거
                    .trim();

            // KoreanCities에 있는 도시인지 확인
            if (KoreanCities.findByName(cleanedResponse).isPresent()) {
                return cleanedResponse;
            }

            return null;

        } catch (Exception e) {
            log.error("AI로 지역명 추출 실패", e);
            return null;
        }
    }
}
