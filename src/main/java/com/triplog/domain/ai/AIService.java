package com.triplog.domain.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.triplog.domain.trip.Trip;
import com.triplog.domain.trip.TripRepository;
import com.triplog.domain.wishlist.WishlistItem;
import com.triplog.domain.wishlist.WishlistItemRepository;
import com.triplog.domain.schedule.ScheduleService;
import com.triplog.dto.RecommendedPlaceDto;
import com.triplog.external.KakaoLocalClient;
import com.triplog.external.OpenAIClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AIService {

    private final AIConversationRepository conversationRepository;
    private final AIMessageRepository messageRepository;
    private final TripRepository tripRepository;
    private final WishlistItemRepository wishlistItemRepository;
    private final ScheduleService scheduleService;
    private final OpenAIClient openAIClient;
    private final KakaoLocalClient kakaoLocalClient;
    private final ObjectMapper objectMapper;

    /**
     * AI 대화 시작
     */
    @Transactional
    public AIConversation startConversation(Long tripId, List<Long> selectedWishlistItemIds) {
        Trip trip = getTripById(tripId);

        // 선택된 위시리스트 조회
        List<WishlistItem> wishlistItems;
        if (selectedWishlistItemIds != null && !selectedWishlistItemIds.isEmpty()) {
            wishlistItems = wishlistItemRepository.findAllById(selectedWishlistItemIds);
        } else {
            // "오늘 포함" 선택된 항목만 가져오기
            wishlistItems = wishlistItemRepository.findByTripAndIsSelectedForToday(trip, true);
        }

        // 컨텍스트 생성
        Map<String, Object> context = new HashMap<>();
        context.put("tripId", tripId);
        context.put("destination", trip.getDestination());
        context.put("travelDate", trip.getTravelDate().toString());
        context.put("travelStyle", trip.getTravelStyle().name());
        context.put("selectedWishlistItemIds", selectedWishlistItemIds);
        context.put("wishlistCount", wishlistItems.size());

        // 대화 생성
        AIConversation conversation = AIConversation.builder()
            .trip(trip)
            .status(AIConversation.Status.ACTIVE)
            .context(context)
            .build();

        AIConversation saved = conversationRepository.save(conversation);

        // 초기 AI 메시지 생성
        String initialMessage = generateInitialMessage(trip, wishlistItems);
        saveAIMessage(saved, initialMessage, null);

        return saved;
    }

    /**
     * 사용자 메시지 처리 및 AI 응답 생성 (스트리밍)
     */
    @Transactional
    public void processUserMessage(Long conversationId, String userMessage,
                                   Consumer<Map<String, Object>> onEvent) {

        AIConversation conversation = getConversationById(conversationId);
        Trip trip = conversation.getTrip();

        // 사용자 메시지 저장
        saveUserMessage(conversation, userMessage);

        // 대화 히스토리 조회
        List<AIMessage> history = getMessages(conversationId);

        // OpenAI 메시지 형식으로 변환
        List<Map<String, String>> messages = buildMessagesFromHistory(trip, conversation.getContext(), history);

        // AI 응답 저장용 버퍼
        StringBuilder responseBuffer = new StringBuilder();
        StringBuilder jsonBuffer = new StringBuilder();

        // OpenAI 스트리밍 호출
        openAIClient.streamChatCompletion(
            messages,
            (chunk) -> {
                try {
                    // JSON 파싱
                    String content = parseChunkContent(chunk);
                    if (content != null && !content.isEmpty()) {
                        responseBuffer.append(content);

                        // 텍스트 청크 전송
                        onEvent.accept(Map.of(
                            "type", "text_chunk",
                            "data", content
                        ));

                        // JSON 데이터 추출 시도
                        if (content.contains("{") || content.contains("}")) {
                            jsonBuffer.append(content);
                        }
                    }
                } catch (Exception e) {
                    log.error("청크 처리 실패", e);
                }
            },
            (status) -> {
                try {
                    String fullResponse = responseBuffer.toString();

                    // JSON 장소 정보 추출
                    Map<String, Object> structuredData = extractStructuredData(jsonBuffer.toString());

                    // AI 응답 저장
                    saveAIMessage(conversation, fullResponse, structuredData);

                    // 완료 이벤트 전송
                    onEvent.accept(Map.of(
                        "type", "completed",
                        "data", Map.of(
                            "message", "응답 완료",
                            "hasStructuredData", structuredData != null
                        )
                    ));

                    log.info("AI 스트리밍 완료: conversationId={}, length={}", conversationId, fullResponse.length());
                } catch (Exception e) {
                    log.error("완료 처리 실패", e);
                    onEvent.accept(Map.of(
                        "type", "error",
                        "data", Map.of("message", "응답 처리 중 오류 발생")
                    ));
                }
            }
        );
    }

    /**
     * AI 일정 적용 (DB에 저장)
     */
    @Transactional
    public void applySchedule(Long conversationId) {
        AIConversation conversation = getConversationById(conversationId);

        // 최신 AI 메시지 조회
        AIMessage latestAIMessage = messageRepository
            .findFirstByConversationAndRoleOrderByCreatedAtDesc(
                conversation, AIMessage.Role.AI)
            .orElseThrow(() -> new IllegalStateException("AI 메시지가 없습니다"));

        if (latestAIMessage.getStructuredData() == null) {
            throw new IllegalStateException("생성된 일정이 없습니다");
        }

        // structured_data에서 장소 정보 추출
        Map<String, Object> structuredData = latestAIMessage.getStructuredData();
        List<Map<String, Object>> scheduleItems = (List<Map<String, Object>>) structuredData.get("scheduleItems");

        if (scheduleItems == null || scheduleItems.isEmpty()) {
            throw new IllegalStateException("일정 데이터가 비어있습니다");
        }

        // ScheduleService를 통해 일괄 추가
        Long tripId = conversation.getTrip().getId();
        scheduleService.batchAddScheduleItems(tripId, scheduleItems);

        log.info("AI 일정 적용 완료: conversationId={}, items={}", conversationId, scheduleItems.size());
    }

    /**
     * AI 장소 추천 (location만으로 인기 장소 추천)
     * 외부 API 호출만 수행하므로 트랜잭션 불필요
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public List<RecommendedPlaceDto> recommendPlaces(String location, Integer count) {
        if (location == null || location.trim().isEmpty()) {
            throw new IllegalArgumentException("여행 지역을 입력해주세요");
        }

        int recommendCount = (count != null && count > 0) ? count : 3;

        // 1. OpenAI에 장소 추천 요청
        String systemPrompt = """
            당신은 한국 여행 전문가입니다.
            사용자가 입력한 지역의 인기 있고 유명한 관광 명소, 맛집, 카페 등을 추천해주세요.

            응답은 반드시 다음 JSON 배열 형식으로만 작성하세요:
            [
              {
                "placeName": "장소명",
                "reason": "추천 이유 (한 문장)",
                "searchKeyword": "카카오맵 검색용 키워드 (장소명 + 지역명)"
              }
            ]

            주의사항:
            - JSON 배열만 출력하세요 (다른 텍스트 포함 금지)
            - 실제로 존재하는 유명한 장소만 추천
            - searchKeyword는 카카오맵에서 정확히 검색될 수 있도록 작성
            """;

        String userPrompt = String.format("%s에서 꼭 가봐야 할 인기 장소 %d곳을 추천해주세요.", location, recommendCount);

        String aiResponse = openAIClient.chatCompletion(systemPrompt, userPrompt);

        if (aiResponse == null || aiResponse.trim().isEmpty()) {
            log.error("OpenAI API 응답 없음");
            return new ArrayList<>();
        }

        log.info("AI 응답: {}", aiResponse);

        // 2. JSON 파싱
        List<Map<String, Object>> recommendations;
        try {
            // JSON 배열 추출 (앞뒤 텍스트 제거)
            String jsonArray = extractJsonArray(aiResponse);
            recommendations = objectMapper.readValue(jsonArray, List.class);
        } catch (JsonProcessingException e) {
            log.error("AI 응답 JSON 파싱 실패: {}", aiResponse, e);
            return new ArrayList<>();
        }

        // 3. 각 추천 장소를 Kakao API로 검색
        List<RecommendedPlaceDto> results = new ArrayList<>();

        for (Map<String, Object> rec : recommendations) {
            String placeName = (String) rec.get("placeName");
            String reason = (String) rec.get("reason");
            String searchKeyword = (String) rec.get("searchKeyword");

            if (searchKeyword == null || searchKeyword.isEmpty()) {
                searchKeyword = placeName + " " + location;
            }

            // Kakao API로 검색
            KakaoLocalClient.SearchResponse searchResponse =
                kakaoLocalClient.searchByKeyword(searchKeyword, null, null, null, 1, 1);

            if (searchResponse.getDocuments() != null && !searchResponse.getDocuments().isEmpty()) {
                // 첫 번째 검색 결과 사용
                KakaoLocalClient.PlaceDocument doc = searchResponse.getDocuments().get(0);

                RecommendedPlaceDto dto = RecommendedPlaceDto.builder()
                    .placeName(doc.getPlaceName())
                    .reason(reason)
                    .category(parseKakaoCategory(doc.getCategoryName()))
                    .address(doc.getAddressName())
                    .roadAddress(doc.getRoadAddressName())
                    .latitude(doc.getY() != null ? Double.parseDouble(doc.getY()) : null)
                    .longitude(doc.getX() != null ? Double.parseDouble(doc.getX()) : null)
                    .phone(doc.getPhone())
                    .placeUrl(doc.getPlaceUrl())
                    .externalPlaceId(doc.getId())
                    .build();

                results.add(dto);
                log.info("장소 추천 성공: {}", doc.getPlaceName());
            } else {
                log.warn("Kakao 검색 결과 없음: keyword={}", searchKeyword);
            }
        }

        return results;
    }

    /**
     * AI 일정 추천 (위시리스트 기반 스케줄 생성)
     * 외부 API 호출만 수행하므로 트랜잭션 불필요
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Map<String, Object> recommendSchedule(Long tripId, List<String> wishlistIds, String prompt) {
        // 1. 여행 정보 조회
        Trip trip = getTripById(tripId);

        // 2. 위시리스트 항목 조회
        List<Long> wishlistIdList = wishlistIds.stream()
            .map(Long::parseLong)
            .collect(Collectors.toList());

        List<WishlistItem> wishlistItems = wishlistItemRepository.findAllById(wishlistIdList);

        if (wishlistItems.isEmpty()) {
            throw new IllegalArgumentException("선택된 위시리스트 항목이 없습니다");
        }

        // 3. 위시리스트 장소 정보 포맷팅
        StringBuilder placesInfo = new StringBuilder();
        for (int i = 0; i < wishlistItems.size(); i++) {
            WishlistItem item = wishlistItems.get(i);
            placesInfo.append(String.format("%d. %s (%s) - %s\n",
                i + 1,
                item.getPlace().getPlaceName(),
                item.getPlace().getCategory(),
                item.getPlace().getAddress()));
        }

        // 4. AI 프롬프트 생성
        String systemPrompt = """
            당신은 한국 여행 일정 최적화 전문가입니다.
            사용자가 선택한 위시리스트 장소들을 바탕으로 효율적인 당일치기 일정을 추천해주세요.

            응답 형식:
            1. 먼저 전체 일정에 대한 간단한 설명을 작성하세요 (2-3문장)
            2. 그 다음 시간순으로 각 장소를 방문하는 일정을 작성하세요
            3. 마지막에 반드시 JSON 배열 형식으로 상세 일정을 작성하세요

            JSON 형식:
            [
              {
                "visitOrder": 1,
                "placeId": 장소ID,
                "placeName": "장소명",
                "arrivalTime": "09:00",
                "durationMinutes": 120,
                "aiComment": "추천 이유 또는 팁"
              }
            ]

            규칙:
            - 당일치기 여행이므로 09:00-21:00 사이에 모든 일정 배치
            - 동선을 고려하여 효율적인 순서로 배치
            - 각 장소별 적절한 체류 시간 할당 (관광지 90-120분, 식당 60-90분, 카페 30-60분)
            - 이동 시간도 고려하여 현실적인 일정 구성
            - 점심/저녁 시간대(12:00-13:30, 18:00-19:30)에는 식당 배치
            - 사용자의 요구사항을 최대한 반영

            주의: JSON 배열은 반드시 포함되어야 하며, placeId는 제공된 장소 목록의 ID를 정확히 사용하세요.
            """;

        String userPrompt = String.format("""
            여행 정보:
            - 제목: %s
            - 날짜: %s (당일치기)
            %s

            선택된 장소:
            %s

            사용자 요구사항:
            %s

            위 장소들을 방문하는 최적의 일정을 추천해주세요.
            """,
            trip.getTitle(),
            trip.getTravelDate().toString(),
            trip.getDestination() != null && !trip.getDestination().isEmpty()
                ? "- 목적지: " + trip.getDestination() : "",
            placesInfo.toString(),
            prompt != null && !prompt.isEmpty() ? prompt : "효율적이고 즐거운 일정으로 추천해주세요"
        );

        // 5. OpenAI 호출
        String aiResponse = openAIClient.chatCompletion(systemPrompt, userPrompt);

        if (aiResponse == null || aiResponse.trim().isEmpty()) {
            log.error("OpenAI API 응답 없음");
            throw new RuntimeException("AI 일정 추천에 실패했습니다");
        }

        log.info("AI 일정 추천 응답: {}", aiResponse);

        // 6. JSON 파싱
        Map<String, Object> rawJson = new HashMap<>();
        try {
            String jsonArray = extractJsonArray(aiResponse);
            if (jsonArray != null && !jsonArray.isEmpty()) {
                List<Map<String, Object>> scheduleItems = objectMapper.readValue(jsonArray, List.class);
                rawJson.put("scheduleItems", scheduleItems);
            }
        } catch (JsonProcessingException e) {
            log.error("AI 응답 JSON 파싱 실패: {}", aiResponse, e);
            // JSON 파싱 실패해도 rawText는 반환
        }

        // 7. 응답 생성
        String itineraryRawId = "raw-" + System.currentTimeMillis();
        Map<String, Object> response = new HashMap<>();
        response.put("itineraryRawId", itineraryRawId);
        response.put("rawText", aiResponse);
        response.put("rawJson", rawJson);
        response.put("used", false);

        return response;
    }

    /**
     * JSON 배열 추출 (AI 응답에서 순수 JSON만 추출)
     */
    private String extractJsonArray(String text) {
        int start = text.indexOf('[');
        int end = text.lastIndexOf(']');

        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }

        // JSON 배열이 없으면 원본 반환
        return text;
    }

    /**
     * Kakao 카테고리명 파싱
     */
    private String parseKakaoCategory(String categoryName) {
        if (categoryName == null || categoryName.isEmpty()) {
            return "기타";
        }

        if (categoryName.contains("음식점")) return "맛집";
        if (categoryName.contains("카페")) return "카페";
        if (categoryName.contains("관광명소")) return "관광지";
        if (categoryName.contains("문화시설")) return "문화시설";
        if (categoryName.contains("숙박")) return "숙박";

        String[] parts = categoryName.split(" > ");
        return parts[parts.length - 1];
    }

    // Helper methods

    private String generateInitialMessage(Trip trip, List<WishlistItem> wishlistItems) {
        return String.format(
            "안녕하세요! %s 여행 일정을 도와드릴게요 😊\n\n" +
            "위시리스트에 %d곳이 있으시네요!\n" +
            "%s\n\n" +
            "어떤 스타일의 여행을 원하시나요?\n" +
            "예: \"%s 당일치기 일정을 정해주세요\"",
            trip.getDestination(),
            wishlistItems.size(),
            formatWishlistSummary(wishlistItems),
            trip.getDestination()
        );
    }

    private String formatWishlistSummary(List<WishlistItem> wishlistItems) {
        if (wishlistItems.isEmpty()) return "";

        StringBuilder sb = new StringBuilder();
        int count = Math.min(wishlistItems.size(), 5); // 최대 5개만 표시

        for (int i = 0; i < count; i++) {
            WishlistItem item = wishlistItems.get(i);
            sb.append(String.format("- %s (%s)\n",
                item.getPlace().getPlaceName(),
                item.getPlace().getCategory()));
        }

        if (wishlistItems.size() > 5) {
            sb.append(String.format("...외 %d곳\n", wishlistItems.size() - 5));
        }

        return sb.toString();
    }

    private String buildSystemPrompt(Trip trip, Map<String, Object> context) {
        return String.format("""
            당신은 여행 일정을 추천하는 AI 어시스턴트입니다.

            여행 정보:
            - 목적지: %s
            - 여행 날짜: %s (당일치기)
            - 여행 스타일: %s

            규칙:
            1. 사용자의 위시리스트를 우선 포함
            2. 동선을 고려한 효율적인 경로
            3. 카테고리 균형 (관광지, 맛집, 카페)
            4. 여행 스타일에 맞는 일정 밀도
            5. 당일치기 여행이므로 하루 일정만 작성

            응답 형식:
            1. 친근한 설명
            2. 시간순 일정
            3. JSON 형식의 장소 정보 (한 줄씩)

            JSON 형식 예시:
            {"visitOrder":1,"placeId":123,"arrivalTime":"09:00","durationMinutes":120,"aiComment":"벚꽃 명소"}
            """,
            trip.getDestination(),
            context.get("travelDate"),
            context.get("travelStyle")
        );
    }

    /**
     * 대화 히스토리를 OpenAI 메시지 형식으로 변환
     */
    private List<Map<String, String>> buildMessagesFromHistory(Trip trip, Map<String, Object> context,
                                                                List<AIMessage> history) {
        List<Map<String, String>> messages = new ArrayList<>();

        // 시스템 프롬프트
        String systemPrompt = buildSystemPrompt(trip, context);
        messages.add(Map.of("role", "system", "content", systemPrompt));

        // 대화 히스토리 (최근 10개만)
        int startIndex = Math.max(0, history.size() - 10);
        for (int i = startIndex; i < history.size(); i++) {
            AIMessage msg = history.get(i);
            String role = msg.getRole() == AIMessage.Role.USER ? "user" : "assistant";
            messages.add(Map.of("role", role, "content", msg.getContent()));
        }

        return messages;
    }

    /**
     * OpenAI 청크에서 실제 컨텐츠 추출
     */
    private String parseChunkContent(String chunk) {
        try {
            Map<String, Object> json = objectMapper.readValue(chunk, Map.class);
            List<Map<String, Object>> choices = (List<Map<String, Object>>) json.get("choices");

            if (choices != null && !choices.isEmpty()) {
                Map<String, Object> delta = (Map<String, Object>) choices.get(0).get("delta");
                if (delta != null && delta.containsKey("content")) {
                    return (String) delta.get("content");
                }
            }
        } catch (Exception e) {
            log.debug("청크 파싱 실패 (정상일 수 있음): {}", chunk);
        }
        return null;
    }

    /**
     * AI 응답에서 JSON 장소 정보 추출
     */
    private Map<String, Object> extractStructuredData(String text) {
        try {
            // JSON 배열 또는 객체 추출
            String jsonText = extractJsonArray(text);
            if (jsonText == null || jsonText.isEmpty()) {
                return null;
            }

            // JSON 파싱 시도
            Object parsed = objectMapper.readValue(jsonText, Object.class);

            // List인 경우 (일정 배열)
            if (parsed instanceof List) {
                List<Map<String, Object>> scheduleItems = (List<Map<String, Object>>) parsed;
                return Map.of("scheduleItems", scheduleItems);
            }

            // Map인 경우 (단일 객체)
            if (parsed instanceof Map) {
                return (Map<String, Object>) parsed;
            }

            return null;
        } catch (Exception e) {
            log.debug("구조화된 데이터 추출 실패: {}", e.getMessage());
            return null;
        }
    }

    @Transactional
    public void saveUserMessage(AIConversation conversation, String content) {
        AIMessage message = AIMessage.builder()
            .conversation(conversation)
            .role(AIMessage.Role.USER)
            .content(content)
            .build();

        messageRepository.save(message);
    }

    @Transactional
    public void saveAIMessage(AIConversation conversation, String content,
                             Map<String, Object> structuredData) {
        AIMessage message = AIMessage.builder()
            .conversation(conversation)
            .role(AIMessage.Role.AI)
            .content(content)
            .structuredData(structuredData)
            .build();

        messageRepository.save(message);
    }

    private Trip getTripById(Long tripId) {
        return tripRepository.findById(tripId)
            .orElseThrow(() -> new IllegalArgumentException("여행을 찾을 수 없습니다: " + tripId));
    }

    private AIConversation getConversationById(Long conversationId) {
        return conversationRepository.findById(conversationId)
            .orElseThrow(() -> new IllegalArgumentException(
                "대화를 찾을 수 없습니다: " + conversationId));
    }

    /**
     * 대화 메시지 목록 조회
     */
    public List<AIMessage> getMessages(Long conversationId) {
        AIConversation conversation = getConversationById(conversationId);
        return messageRepository.findByConversationOrderByCreatedAtAsc(conversation);
    }
}
