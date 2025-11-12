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
            wishlistItems = wishlistItemRepository.findByTripOrderByCreatedAtDesc(trip);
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
     * TODO: 완전한 스트리밍 구현 필요
     * - OpenAI 청크 파싱 및 버퍼링
     * - JSON 추출 로직
     * - 에러 핸들링 및 타임아웃 처리
     */
    @Transactional
    public void processUserMessage(Long conversationId, String userMessage,
                                   Consumer<Map<String, Object>> onEvent) {

        AIConversation conversation = getConversationById(conversationId);
        Trip trip = conversation.getTrip();

        // 사용자 메시지 저장
        saveUserMessage(conversation, userMessage);

        // TODO: 대화 히스토리 조회 및 컨텍스트 구성

        // TODO: AI 프롬프트 생성
        String systemPrompt = buildSystemPrompt(trip, conversation.getContext());
        // String userPrompt = buildUserPrompt(...);

        // TODO: OpenAI 스트리밍 호출
        // - 청크 단위로 응답 받기
        // - JSON 파싱 (중간에 잘린 JSON 처리)
        // - 실시간으로 프론트에 전송

        // 임시: 간단한 응답만 전송
        String tempResponse = "안녕하세요! AI 스트리밍 기능을 구현 중입니다.";

        saveAIMessage(conversation, tempResponse, null);

        onEvent.accept(Map.of(
            "type", "text_chunk",
            "data", tempResponse
        ));

        onEvent.accept(Map.of(
            "type", "completed",
            "data", Map.of("message", "응답 완료")
        ));

        log.info("AI 스트리밍 구현 중 - 임시 응답 전송");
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

    // TODO: 대화 히스토리를 포함한 사용자 프롬프트 생성
    // private String buildUserPrompt(Trip trip, List<AIMessage> history, String userMessage) { ... }

    // TODO: AI 응답에서 JSON 장소 정보 추출 (청크 분할 처리 필요)
    // private Map<String, Object> parsePlace(String text) { ... }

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
