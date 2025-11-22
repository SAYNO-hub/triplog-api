package com.triplog.domain.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.triplog.domain.place.Place;
import com.triplog.domain.place.PlaceRepository;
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

import java.math.BigDecimal;
import java.time.LocalDate;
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
    private final PlaceRepository placeRepository;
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
            // TODAY_SCHEDULE 상태인 항목만 가져오기 (2-stage wishlist 시스템)
            wishlistItems = wishlistItemRepository.findByTripAndStatus(trip, WishlistItem.Status.TODAY_SCHEDULE);
        }

        // 위시리스트가 부족하면 자동 추천 (최소 5개 권장)
        final int MIN_WISHLIST_ITEMS = 5;
        if (wishlistItems.size() < MIN_WISHLIST_ITEMS) {
            log.info("위시리스트 항목이 {}개로 부족하여 자동 추천 시작: tripId={}, destination={}",
                wishlistItems.size(), tripId, trip.getDestination());

            List<WishlistItem> autoRecommended = autoRecommendPlaces(trip, MIN_WISHLIST_ITEMS - wishlistItems.size());
            wishlistItems = new ArrayList<>(wishlistItems);
            wishlistItems.addAll(autoRecommended);

            log.info("자동 추천 완료: {}개 장소 추가됨, 총 위시리스트={}개", autoRecommended.size(), wishlistItems.size());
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

        // OpenAI 스트리밍 호출
        openAIClient.streamChatCompletion(
            messages,
            (chunk) -> {
                try {
                    // JSON 파싱
                    String content = parseChunkContent(chunk);
                    if (content != null && !content.isEmpty()) {
                        responseBuffer.append(content);

                        // CHAT 이벤트 전송 (텍스트 스트리밍)
                        onEvent.accept(Map.of(
                            "type", "CHAT",
                            "data", Map.of(
                                "text", content,
                                "index", responseBuffer.length()
                            )
                        ));

                        // JSON 수집은 responseBuffer에서 자동으로 처리됨 (전체 응답 사용)
                    }
                } catch (Exception e) {
                    log.error("청크 처리 실패", e);
                }
            },
            (status) -> {
                try {
                    String fullResponse = responseBuffer.toString();

                    // JSON 장소 정보 추출 (전체 응답에서 JSON 배열 추출)
                    Map<String, Object> structuredData = extractStructuredData(fullResponse);

                    // SCHEDULE_ITEM 이벤트 전송 (장소 정보가 있으면)
                    if (structuredData != null && structuredData.containsKey("scheduleItems")) {
                        List<Map<String, Object>> scheduleItems =
                            (List<Map<String, Object>>) structuredData.get("scheduleItems");

                        for (int i = 0; i < scheduleItems.size(); i++) {
                            Map<String, Object> item = scheduleItems.get(i);

                            // SCHEDULE_ITEM 이벤트 발송 (지도 마커 + 일정 정보용)
                            Map<String, Object> scheduleItemData = new HashMap<>();
                            scheduleItemData.put("visitOrder", item.getOrDefault("visitOrder", i + 1));
                            scheduleItemData.put("wishlistId", item.get("wishlistId"));
                            scheduleItemData.put("placeName", item.getOrDefault("placeName", "알 수 없음"));
                            scheduleItemData.put("lat", item.getOrDefault("lat", 0.0));
                            scheduleItemData.put("lng", item.getOrDefault("lng", 0.0));
                            scheduleItemData.put("arrivalTime", item.get("arrivalTime"));
                            scheduleItemData.put("durationMinutes", item.get("durationMinutes"));
                            scheduleItemData.put("aiComment", item.getOrDefault("aiComment", ""));

                            onEvent.accept(Map.of(
                                "type", "SCHEDULE_ITEM",
                                "data", scheduleItemData
                            ));
                        }
                    }

                    // AI 응답 저장
                    AIMessage savedMessage = saveAIMessage(conversation, fullResponse, structuredData);

                    // DONE 이벤트 전송 (스트림 종료)
                    onEvent.accept(Map.of(
                        "type", "DONE",
                        "data", Map.of(
                            "message", "응답 완료",
                            "messageId", savedMessage.getId(),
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
     *
     * @param conversationId 대화 ID
     * @param date 일정 날짜
     * @param wishlistIds 위시리스트 ID 목록 (visitOrder 순서대로) - 방식 1
     * @param aiMessageId AI 메시지 ID (structuredData에서 자동 추출) - 방식 2
     */
    @Transactional
    public void applySchedule(Long conversationId, LocalDate date, List<Long> wishlistIds, Long aiMessageId) {
        AIConversation conversation = getConversationById(conversationId);
        Long tripId = conversation.getTrip().getId();

        // 방식 2: aiMessageId로 자동 추출
        if (aiMessageId != null) {
            log.info("aiMessageId를 사용한 일정 적용: conversationId={}, aiMessageId={}", conversationId, aiMessageId);
            wishlistIds = extractWishlistIdsFromMessage(aiMessageId);
        }

        // 검증
        if (wishlistIds == null || wishlistIds.isEmpty()) {
            throw new IllegalArgumentException("위시리스트 ID 목록이 비어있습니다. aiMessageId 또는 wishlistIds 중 하나는 필수입니다.");
        }

        // wishlistIds를 순서대로 조회
        List<WishlistItem> wishlistItems = wishlistItemRepository.findAllById(wishlistIds);

        if (wishlistItems.size() != wishlistIds.size()) {
            throw new IllegalArgumentException("일부 위시리스트 항목을 찾을 수 없습니다");
        }

        // wishlistIds 순서대로 정렬 (중요: AI가 추천한 순서를 유지)
        Map<Long, WishlistItem> wishlistMap = wishlistItems.stream()
            .collect(Collectors.toMap(WishlistItem::getId, item -> item));

        List<WishlistItem> orderedWishlistItems = wishlistIds.stream()
            .map(wishlistMap::get)
            .toList();

        // Schedule 생성을 위한 데이터 준비
        List<Map<String, Object>> scheduleItems = new ArrayList<>();
        for (int i = 0; i < orderedWishlistItems.size(); i++) {
            WishlistItem wishlistItem = orderedWishlistItems.get(i);
            Map<String, Object> scheduleItem = new HashMap<>();

            scheduleItem.put("placeId", wishlistItem.getPlace().getId());
            scheduleItem.put("visitOrder", i + 1); // 배열 인덱스 + 1
            // arrivalTime과 durationMinutes는 null로 설정 (프론트엔드에서 나중에 설정 가능)
            scheduleItem.put("arrivalTime", null);
            scheduleItem.put("durationMinutes", null);
            scheduleItem.put("aiComment", null);

            scheduleItems.add(scheduleItem);
        }

        // ScheduleService를 통해 일괄 추가
        scheduleService.batchAddScheduleItems(tripId, scheduleItems);

        // 위시리스트 상태 업데이트: Schedule에 추가되었으므로 isScheduled = true, status = ARCHIVED
        orderedWishlistItems.forEach(WishlistItem::markAsScheduled);

        log.info("AI 일정 적용 완료: conversationId={}, wishlistIds={}, items={}, archived={}",
            conversationId, wishlistIds, scheduleItems.size(), orderedWishlistItems.size());
    }

    /**
     * AI 메시지에서 wishlistIds 추출
     *
     * @param aiMessageId AI 메시지 ID
     * @return wishlistIds 목록 (visitOrder 순서대로)
     */
    private List<Long> extractWishlistIdsFromMessage(Long aiMessageId) {
        AIMessage message = messageRepository.findById(aiMessageId)
            .orElseThrow(() -> new IllegalArgumentException("AI 메시지를 찾을 수 없습니다: " + aiMessageId));

        // structuredData가 없으면 에러
        Map<String, Object> structuredData = message.getStructuredData();
        if (structuredData == null || structuredData.isEmpty()) {
            throw new IllegalArgumentException("해당 AI 메시지에 일정 데이터가 없습니다. structuredData가 비어있습니다.");
        }

        // scheduleItems 추출
        Object scheduleItemsObj = structuredData.get("scheduleItems");
        if (!(scheduleItemsObj instanceof List)) {
            throw new IllegalArgumentException("해당 AI 메시지에 scheduleItems가 없습니다.");
        }

        List<Map<String, Object>> scheduleItems = (List<Map<String, Object>>) scheduleItemsObj;
        if (scheduleItems.isEmpty()) {
            throw new IllegalArgumentException("scheduleItems가 비어있습니다.");
        }

        // wishlistId 추출 (visitOrder 순서대로 - Stream API 사용)
        List<Long> wishlistIds = scheduleItems.stream()
            .map(item -> {
                Object wishlistIdObj = item.get("wishlistId");
                if (wishlistIdObj == null) {
                    throw new IllegalArgumentException("scheduleItems에 wishlistId가 없습니다.");
                }
                if (!(wishlistIdObj instanceof Number)) {
                    throw new IllegalArgumentException("wishlistId가 숫자가 아닙니다: " + wishlistIdObj);
                }
                return ((Number) wishlistIdObj).longValue();
            })
            .toList();

        log.info("AI 메시지에서 wishlistIds 추출 완료: aiMessageId={}, wishlistIds={}", aiMessageId, wishlistIds);
        return wishlistIds;
    }

    /**
     * 위시리스트 자동 추천 (Kakao API로 인기 장소 검색 후 자동 추가)
     *
     * @param trip 여행 정보
     * @param count 추천할 장소 개수
     * @return 자동 추가된 위시리스트 항목 목록
     */
    @Transactional
    public List<WishlistItem> autoRecommendPlaces(Trip trip, int count) {
        String destination = trip.getDestination();
        if (destination == null || destination.trim().isEmpty()) {
            log.warn("여행 목적지가 없어 자동 추천을 건너뜁니다: tripId={}", trip.getId());
            return new ArrayList<>();
        }

        List<WishlistItem> recommendedItems = new ArrayList<>();

        try {
            // 1. Kakao 키워드 검색 (목적지 + 관광지/명소)
            String searchKeyword = destination + " 관광지";
            KakaoLocalClient.SearchResponse searchResponse = kakaoLocalClient.searchByKeyword(
                searchKeyword,
                null, null,  // x, y 좌표
                null,         // radius
                1,            // 첫 페이지
                Math.min(count, 15)  // 최대 15개
            );

            if (searchResponse.getDocuments() == null || searchResponse.getDocuments().isEmpty()) {
                log.warn("Kakao 검색 결과 없음: destination={}, keyword={}", destination, searchKeyword);
                return recommendedItems;
            }

            // 2. 각 검색 결과를 Place + WishlistItem으로 저장
            int addedCount = 0;
            for (KakaoLocalClient.PlaceDocument doc : searchResponse.getDocuments()) {
                if (addedCount >= count) break;

                try {
                    // Place 존재 여부 확인
                    Place place = placeRepository.findByExternalPlaceId(doc.getId())
                        .orElseGet(() -> {
                            // Place가 없으면 새로 생성
                            Place newPlace = Place.builder()
                                .externalPlaceId(doc.getId())
                                .placeName(doc.getPlaceName())
                                .address(doc.getAddressName())
                                .latitude(doc.getY() != null ? new BigDecimal(doc.getY()) : BigDecimal.ZERO)
                                .longitude(doc.getX() != null ? new BigDecimal(doc.getX()) : BigDecimal.ZERO)
                                .category(parseKakaoCategory(doc.getCategoryName()))
                                .phone(doc.getPhone())
                                .build();

                            return placeRepository.save(newPlace);
                        });

                    // 이미 위시리스트에 있는지 확인 (중복 방지)
                    if (wishlistItemRepository.existsByTripAndPlace(trip, place)) {
                        log.debug("이미 위시리스트에 존재하는 장소 건너뜀: {}", place.getPlaceName());
                        continue;
                    }

                    // WishlistItem 생성 (isAiSuggested=true, status=BOOKMARKED가 기본값)
                    WishlistItem wishlistItem = WishlistItem.builder()
                        .trip(trip)
                        .place(place)
                        .isAiSuggested(true)  // AI가 자동 추천한 항목임을 표시
                        .isScheduled(false)
                        .build();

                    WishlistItem saved = wishlistItemRepository.save(wishlistItem);
                    recommendedItems.add(saved);
                    addedCount++;

                    log.info("자동 추천 장소 추가: {} (wishlistId={})", place.getPlaceName(), saved.getId());

                } catch (Exception e) {
                    log.error("장소 추가 실패: {}", doc.getPlaceName(), e);
                }
            }

            log.info("총 {}개 장소 자동 추천 완료: destination={}", recommendedItems.size(), destination);

        } catch (Exception e) {
            log.error("Kakao API 호출 실패: destination={}", destination, e);
        }

        return recommendedItems;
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
    public Map<String, Object> recommendSchedule(Long tripId, List<Long> wishlistIds, String prompt) {
        // 1. 여행 정보 조회
        Trip trip = getTripById(tripId);

        // 2. 위시리스트 항목 조회
        List<WishlistItem> wishlistItems = wishlistItemRepository.findAllById(wishlistIds);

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

            JSON 형식 (필수 필드 포함):
            [
              {
                "visitOrder": 1,
                "wishlistId": 위시리스트ID,
                "placeName": "경복궁",
                "lat": 37.5796,
                "lng": 126.977,
                "arrivalTime": "09:00",
                "durationMinutes": 120,
                "aiComment": "조선 왕궁의 역사를 느낄 수 있는 곳"
              }
            ]

            규칙:
            - 당일치기 여행이므로 09:00-21:00 사이에 모든 일정 배치
            - 동선을 고려하여 효율적인 순서로 배치
            - 각 장소별 적절한 체류 시간 할당 (관광지 90-120분, 식당 60-90분, 카페 30-60분)
            - 이동 시간도 고려하여 현실적인 일정 구성
            - 점심/저녁 시간대(12:00-13:30, 18:00-19:30)에는 식당 배치
            - 사용자의 요구사항을 최대한 반영

            중요사항:
            - JSON 배열은 반드시 포함되어야 합니다
            - wishlistId는 제공된 위시리스트 목록의 ID를 정확히 사용하세요
            - placeName, lat(위도), lng(경도) 필드는 필수입니다
            - 좌표는 실제 장소의 정확한 좌표를 사용하세요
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
            1. **중요: 사용자가 특정 지역을 명시한 경우 (예: "제주도 일정 짜줘"), 위시리스트에서 해당 지역의 장소만 사용하세요**
            2. **위시리스트에 해당 지역 장소가 없거나 부족한 경우, 사용자에게 "위시리스트에 [지역명] 장소가 없습니다. 위시리스트를 먼저 추가하시거나, 다른 지역으로 일정을 짜드릴까요?" 라고 물어보세요**
            3. 사용자가 지역을 명시하지 않은 경우에만 위시리스트 전체를 사용
            4. 동선을 고려한 효율적인 경로
            5. 카테고리 균형 (관광지, 맛집, 카페)
            6. 여행 스타일에 맞는 일정 밀도
            7. 당일치기 여행이므로 하루 일정만 작성
            8. 사용자가 장소 추천을 요청하면 실제 존재하는 인기 명소를 추천하고 좌표를 포함하세요

            응답 형식:
            1. 친근한 설명
            2. 시간순 일정 설명
            3. 마지막에 반드시 JSON 배열 형식으로 상세 일정을 작성

            JSON 형식 (필수 필드 포함):
            [
              {
                "visitOrder": 1,
                "wishlistId": 위시리스트ID,
                "placeName": "경복궁",
                "lat": 37.5796,
                "lng": 126.977,
                "arrivalTime": "09:00",
                "durationMinutes": 120,
                "aiComment": "조선 왕궁의 역사를 느낄 수 있는 곳"
              }
            ]

            중요: JSON에는 반드시 wishlistId, placeName, lat(위도), lng(경도) 필드가 포함되어야 합니다.
            좌표는 실제 장소의 정확한 좌표를 사용하세요.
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
            log.info("extractStructuredData 호출 - text length: {}", text.length());
            log.info("extractStructuredData - 첫 100자: {}", text.length() > 100 ? text.substring(0, 100) : text);

            // JSON 배열 또는 객체 추출
            String jsonText = extractJsonArray(text);
            log.info("extractJsonArray 결과 - jsonText length: {}, content: {}",
                jsonText != null ? jsonText.length() : 0,
                jsonText != null && jsonText.length() > 200 ? jsonText.substring(0, 200) + "..." : jsonText);

            if (jsonText == null || jsonText.isEmpty()) {
                log.warn("JSON 추출 실패 - jsonText is null or empty");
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
    public AIMessage saveAIMessage(AIConversation conversation, String content,
                                   Map<String, Object> structuredData) {
        AIMessage message = AIMessage.builder()
            .conversation(conversation)
            .role(AIMessage.Role.AI)
            .content(content)
            .structuredData(structuredData)
            .build();

        return messageRepository.save(message);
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
