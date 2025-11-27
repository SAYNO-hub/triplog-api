package com.triplog.domain.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.triplog.domain.place.Place;
import com.triplog.domain.place.PlaceRepository;
import com.triplog.domain.schedule.ScheduleService;
import com.triplog.domain.trip.Trip;
import com.triplog.domain.trip.TripRepository;
import com.triplog.domain.wishlist.WishlistItem;
import com.triplog.domain.wishlist.WishlistItemRepository;
import com.triplog.dto.RecommendedPlaceDto;
import com.triplog.external.KakaoLocalClient;
import com.triplog.external.OpenAIClient;
import com.triplog.util.GeoUtils;
import com.triplog.util.KoreanCities;
import com.triplog.util.LocationExtractor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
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
    private final LocationExtractor locationExtractor;

    /**
     * AI 대화 시작
     *
     * - 외부 API 호출(Kakao 자동 추천)은 트랜잭션 밖에서 수행
     * - 실제 DB에 대화/메시지를 저장하는 구간만 @Transactional 로 묶음
     */
    public AIConversation startConversation(Long tripId, List<Long> selectedWishlistItemIds) {
        Trip trip = getTripById(tripId);

        // 선택된 위시리스트 조회
        List<WishlistItem> wishlistItems = getInitialWishlistItems(trip, selectedWishlistItemIds);

        // 위시리스트가 부족하면 자동 추천 (최소 6개 권장 - 국내 당일치기 평균 4-6곳 기준)
        final int MIN_WISHLIST_ITEMS = 6;
        if (wishlistItems.size() < MIN_WISHLIST_ITEMS) {
            log.info("위시리스트 항목이 {}개로 부족하여 자동 추천 시작 (최소 {}개): tripId={}, destination={}",
                    wishlistItems.size(), MIN_WISHLIST_ITEMS, tripId, trip.getDestination());

            // Kakao API 호출 → 트랜잭션 밖에서 수행
            List<WishlistItem> autoRecommended = autoRecommendPlaces(trip, MIN_WISHLIST_ITEMS - wishlistItems.size());

            wishlistItems = new ArrayList<>(wishlistItems);
            wishlistItems.addAll(autoRecommended);

            log.info("자동 추천 완료: {}개 장소 추가됨, 총 위시리스트={}개", autoRecommended.size(), wishlistItems.size());
        }

        // 실제 DB에 대화 및 초기 메시지를 저장하는 구간만 짧게 트랜잭션 처리
        return createConversationWithInitialMessage(trip, wishlistItems, selectedWishlistItemIds);
    }

    /**
     * 초기 위시리스트 조회 (선택된 ID 우선, 없으면 TODAY_SCHEDULE)
     */
    private List<WishlistItem> getInitialWishlistItems(Trip trip, List<Long> selectedWishlistItemIds) {
        if (selectedWishlistItemIds != null && !selectedWishlistItemIds.isEmpty()) {
            return wishlistItemRepository.findAllById(selectedWishlistItemIds);
        } else {
            // "오늘 포함" 선택된 항목만 가져오기 (TODAY_SCHEDULE 상태)
            return wishlistItemRepository.findByTripAndStatus(trip, WishlistItem.Status.TODAY_SCHEDULE);
        }
    }

    /**
     * 실제 DB에 대화와 초기 AI 메시지를 저장하는 메서드
     */
    @Transactional
    protected AIConversation createConversationWithInitialMessage(
            Trip trip,
            List<WishlistItem> wishlistItems,
            List<Long> selectedWishlistItemIds
    ) {
        // 컨텍스트 생성
        Map<String, Object> context = new HashMap<>();
        context.put("tripId", trip.getId());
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
     *
     * ⚠️ 트랜잭션 전략:
     * - 이 메서드 자체는 트랜잭션을 열지 않음 (NOT_SUPPORTED)
     *   → SSE + OpenAI 스트리밍 동안 DB 커넥션 점유 방지
     * - 사용자/AI 메시지 저장은 REQUIRES_NEW 메서드에서 별도 트랜잭션으로 짧게 처리
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @SuppressWarnings("unchecked")
    public void processUserMessage(Long conversationId, String userMessage,
                                   Consumer<Map<String, Object>> onEvent) {

        AIConversation conversation = getConversationById(conversationId);
        Trip trip = conversation.getTrip();

        // 사용자 메시지 저장 (별도 트랜잭션)
        saveUserMessage(conversation, userMessage);

        // 대화 히스토리 조회
        List<AIMessage> history = getMessages(conversationId);

        // 위시리스트 조회 (대화 컨텍스트에서)
        List<WishlistItem> wishlistItems = getWishlistItemsFromContext(conversation);

        // 지역 기반 필터링 적용
        LocationFilterResult filterResult = filterByLocation(wishlistItems, userMessage, trip);
        List<WishlistItem> filteredWishlistItems = filterResult.getFilteredItems();

        // OpenAI 메시지 형식으로 변환 (필터링된 위시리스트 사용)
        List<Map<String, String>> messages = buildMessagesFromHistory(trip, conversation.getContext(), history, filteredWishlistItems, filterResult);

        // AI 응답 저장용 버퍼
        StringBuilder responseBuffer = new StringBuilder();

        // SSE 실시간 스트리밍용 변수
        final int[] lastSentLength = {0};  // 마지막으로 전송한 텍스트 길이

        // OpenAI 스트리밍 호출
        openAIClient.streamChatCompletion(
            messages,
            (chunk) -> {
                try {
                    // JSON 파싱
                    String content = parseChunkContent(chunk);
                    if (content != null && !content.isEmpty()) {
                        responseBuffer.append(content);

                        // ✅ SSE 실시간 스트리밍: textResponse 부분만 실시간 전송
                        String currentText = null;
                        try {
                            currentText = extractTextResponsePartial(responseBuffer.toString());
                        } catch (Exception e) {
                            // Structured Outputs 파싱 실패 - Legacy 형식일 수 있음
                            log.debug("textResponse 필드 없음 - Legacy 형식 체크");
                        }

                        // Structured Outputs 파싱 실패 시 Legacy 형식 시도
                        if (currentText == null) {
                            String buffer = responseBuffer.toString();

                            if (!buffer.trim().startsWith("{")) {
                                // Legacy 형식: "텍스트...\n{...}" 또는 "텍스트...\n[...]"
                                log.warn("⚠️ OpenAI가 Structured Outputs 형식을 지키지 않음 - Legacy 형식 추출 시도");

                                // JSON 앞의 텍스트 부분만 추출
                                String textOnly = extractTextBeforeJson(buffer);
                                if (textOnly != null) {
                                    currentText = textOnly;
                                    log.info("✅ Legacy 형식에서 텍스트 추출 성공 (길이: {})", textOnly.length());
                                } else {
                                    // 텍스트 추출 실패 시 전체 사용 (최후의 수단)
                                    currentText = buffer;
                                    log.error("❌ 텍스트 추출 실패 - 전체 응답 사용 (JSON 포함 가능)");
                                }
                            } else {
                                // JSON으로 시작하지만 textResponse 값을 아직 추출 못함
                                // 스트리밍 중이므로 다음 청크를 기다림 (아무것도 전송하지 않음)
                                log.debug("JSON 파싱 중 - textResponse 대기 (버퍼 길이: {})", buffer.length());
                                // currentText는 null로 유지 - 아무것도 전송하지 않음
                            }
                        }

                        if (currentText != null && currentText.length() > lastSentLength[0]) {
                            // 새로운 부분만 추출
                            String newText = currentText.substring(lastSentLength[0]);

                            // CHAT 이벤트 전송 (실시간)
                            try {
                                onEvent.accept(Map.of(
                                    "type", "CHAT",
                                    "data", Map.of(
                                        "text", newText,
                                        "index", currentText.length()
                                    )
                                ));
                                lastSentLength[0] = currentText.length();
                                log.debug("SSE 스트리밍: {}자 전송 (전체 {}자)", newText.length(), currentText.length());
                            } catch (Exception e) {
                                log.error("CHAT 이벤트 전송 실패", e);
                            }
                        }
                    }
                } catch (Exception e) {
                    log.error("청크 처리 실패 (계속 진행)", e);
                    // 에러가 발생해도 스트리밍은 계속 진행
                }
            },
            (status) -> {
                try {
                    String fullResponse = responseBuffer.toString();
                    log.info("=== OpenAI 전체 응답 (길이: {}) ===\n{}", fullResponse.length(), fullResponse);

                    // JSON 장소 정보 추출 (전체 응답에서 JSON 구조 추출)
                    Map<String, Object> structuredData = null;
                    try {
                        structuredData = extractStructuredData(fullResponse);
                        log.info("JSON 파싱 성공: structuredData={}", structuredData != null);
                    } catch (Exception e) {
                        log.error("JSON 파싱 실패 - fullResponse:\n{}", fullResponse, e);
                    }

                    // textResponse는 이미 실시간으로 전송했으므로 여기서는 추출만
                    String textResponse = null;
                    if (structuredData != null && structuredData.containsKey("textResponse")) {
                        textResponse = (String) structuredData.get("textResponse");
                        log.info("✅ textResponse 추출 성공 (길이: {})", textResponse.length());
                        // ✅ CHAT 이벤트는 이미 실시간으로 전송됨 (중복 제거)
                    } else {
                        // structuredData가 없으면 fullResponse를 그대로 사용
                        textResponse = fullResponse;
                        log.error("❌ structuredData 없음 - OpenAI가 JSON 형식을 지키지 않음");
                        log.error("fullResponse 일부: {}", fullResponse.substring(0, Math.min(200, fullResponse.length())));
                    }

                    // ✅ MARKER 이벤트 전송 (각 장소별 - 프론트 호환성)
                    List<Map<String, Object>> scheduleItems = null;
                    if (structuredData != null && structuredData.containsKey("scheduleItems")) {
                        scheduleItems = (List<Map<String, Object>>) structuredData.get("scheduleItems");
                        log.info("scheduleItems 추출: {}개 항목", scheduleItems != null ? scheduleItems.size() : 0);

                        // ⚠️ scheduleItems가 비어있으면 경고
                        if (scheduleItems == null || scheduleItems.isEmpty()) {
                            log.warn("⚠️ OpenAI가 scheduleItems를 비우거나 안 보냄 - 일정 생성 실패");
                        }

                        // ✅ wishlistId 검증: 존재하지 않는 ID 필터링
                        if (scheduleItems != null && !scheduleItems.isEmpty()) {
                            scheduleItems = validateAndFilterScheduleItems(scheduleItems, trip);
                            log.info("wishlistId 검증 완료: 유효한 항목 {}개", scheduleItems.size());
                        }

                        if (scheduleItems != null && !scheduleItems.isEmpty()) {
                            // MARKER 이벤트 발송 (지도 마커용 + 일정 정보 - 각 장소별)
                            for (int i = 0; i < scheduleItems.size(); i++) {
                                try {
                                    Map<String, Object> item = scheduleItems.get(i);

                                    // ✅ 확장된 MARKER 데이터 (기존 필드 + 일정 정보)
                                    Map<String, Object> markerData = new HashMap<>();
                                    markerData.put("wishlistId", item.get("wishlistId"));
                                    markerData.put("name", item.getOrDefault("placeName", "알 수 없음"));
                                    markerData.put("lat", item.getOrDefault("lat", 0.0));
                                    markerData.put("lng", item.getOrDefault("lng", 0.0));
                                    markerData.put("order", item.getOrDefault("visitOrder", i + 1));
                                    markerData.put("arrivalTime", item.get("arrivalTime"));  // 도착 시간
                                    markerData.put("durationMinutes", item.get("durationMinutes"));  // 체류 시간
                                    markerData.put("description", item.getOrDefault("aiComment", ""));

                                    onEvent.accept(Map.of(
                                        "type", "MARKER",
                                        "data", markerData
                                    ));
                                    log.debug("✅ MARKER 이벤트 전송: {} (order={}, arrivalTime={})",
                                        markerData.get("name"), markerData.get("order"), markerData.get("arrivalTime"));
                                } catch (Exception e) {
                                    log.error("MARKER 이벤트 전송 실패 - item index: {}", i, e);
                                }
                            }
                            log.info("✅ MARKER 이벤트 전송 완료: {}개 항목", scheduleItems.size());

                            // ✅ 프론트엔드 Legacy 호환: scheduleItems를 JSON 텍스트로 CHAT 이벤트 전송
                            try {
                                StringBuilder jsonText = new StringBuilder("\n\n");
                                for (int j = 0; j < scheduleItems.size(); j++) {
                                    Map<String, Object> item = scheduleItems.get(j);
                                    String itemJson = objectMapper.writeValueAsString(item);
                                    jsonText.append(itemJson);
                                    if (j < scheduleItems.size() - 1) {
                                        jsonText.append(",\n");
                                    }
                                }

                                onEvent.accept(Map.of(
                                    "type", "CHAT",
                                    "data", Map.of(
                                        "text", jsonText.toString(),
                                        "index", lastSentLength[0] + jsonText.length()
                                    )
                                ));
                                log.info("✅ scheduleItems JSON 텍스트 전송 완료 (Legacy 호환)");
                            } catch (Exception e) {
                                log.error("scheduleItems JSON 텍스트 전송 실패", e);
                            }
                        }
                    } else {
                        log.warn("⚠️ scheduleItems 없음 - structuredData={}", structuredData);
                    }

                    // ✅ AI 응답 저장 (content = textResponse만, structuredData = scheduleItems)
                    Map<String, Object> dataToStore = null;
                    if (scheduleItems != null && !scheduleItems.isEmpty()) {
                        dataToStore = Map.of("scheduleItems", scheduleItems);
                    }

                    AIMessage savedMessage = saveAIMessage(
                        conversation,
                        textResponse,
                        dataToStore
                    );

                    // DONE 이벤트 전송 (스트림 종료 + 전체 일정 데이터)
                    Map<String, Object> doneData = new HashMap<>();
                    doneData.put("message", "응답 완료");
                    doneData.put("messageId", savedMessage.getId());
                    doneData.put("hasScheduleItems", scheduleItems != null && !scheduleItems.isEmpty());

                    // ✅ 프론트엔드 호환성: DONE 이벤트에 scheduleItems 포함
                    if (scheduleItems != null && !scheduleItems.isEmpty()) {
                        doneData.put("scheduleItems", scheduleItems);
                        log.info("✅ DONE 이벤트에 scheduleItems 포함 (호환성 모드)");
                    }

                    onEvent.accept(Map.of("type", "DONE", "data", doneData));

                    log.info("✅ AI 스트리밍 완료: conversationId={}, scheduleItemsCount={}, textLength={}",
                        conversationId,
                        scheduleItems != null ? scheduleItems.size() : 0,
                        textResponse.length());
                } catch (Exception e) {
                    log.error("❌ 완료 처리 실패", e);
                    try {
                        onEvent.accept(Map.of(
                            "type", "error",
                            "data", Map.of("message", "응답 처리 중 오류 발생: " + e.getMessage())
                        ));
                    } catch (Exception e2) {
                        log.error("에러 이벤트 전송도 실패", e2);
                    }
                }
            }
        );
    }

    /**
     * AI 일정 적용 (DB에 저장)
     *
     * @param conversationId 대화 ID
     * @param wishlistIds 위시리스트 ID 목록 (visitOrder 순서대로) - 방식 1
     * @param aiMessageId AI 메시지 ID (structuredData에서 자동 추출) - 방식 2
     */
    @Transactional
    public void applySchedule(Long conversationId, List<Long> wishlistIds, Long aiMessageId) {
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

        // wishlistIds를 순서대로 조회 (중복 허용)
        List<WishlistItem> allWishlistItems = wishlistItemRepository.findAllById(wishlistIds);

        // ID → WishlistItem 매핑 (중복된 ID도 처리 가능)
        Map<Long, WishlistItem> wishlistMap = allWishlistItems.stream()
            .collect(Collectors.toMap(WishlistItem::getId, item -> item));

        // 누락된 ID 확인 (경고만 출력, 예외 던지지 않음)
        Set<Long> uniqueIds = new HashSet<>(wishlistIds);
        if (wishlistMap.size() != uniqueIds.size()) {
            Set<Long> missingIds = new HashSet<>(uniqueIds);
            missingIds.removeAll(wishlistMap.keySet());
            log.warn("⚠️ 일부 위시리스트 항목을 찾을 수 없어 건너뜁니다. Missing IDs: {} (존재하는 항목: {}개)",
                    missingIds, wishlistMap.size());
        }

        // wishlistIds 순서대로 WishlistItem 배열 생성 (존재하지 않는 ID는 건너뜀)
        List<WishlistItem> orderedWishlistItems = wishlistIds.stream()
            .map(wishlistMap::get)
            .filter(Objects::nonNull)
            .toList();

        // 유효한 위시리스트 항목이 하나도 없으면 에러
        if (orderedWishlistItems.isEmpty()) {
            throw new IllegalArgumentException("유효한 위시리스트 항목이 없습니다. 모든 ID가 존재하지 않습니다.");
        }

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
        // 중복 제거하여 각 위시리스트는 한 번만 업데이트
        Set<WishlistItem> uniqueWishlistItems = new HashSet<>(orderedWishlistItems);
        uniqueWishlistItems.forEach(WishlistItem::markAsScheduled);

        log.info("AI 일정 적용 완료: conversationId={}, wishlistIds={}, scheduleItems={}, uniqueWishlistItems={}, totalVisits={}",
            conversationId, wishlistIds, scheduleItems.size(), uniqueWishlistItems.size(), orderedWishlistItems.size());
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
     * - Kakao API 호출은 트랜잭션 밖에서 수행
     * - Place/WishlistItem 저장만 별도의 짧은 트랜잭션에서 처리
     *
     * @param trip 여행 정보
     * @param count 추천할 장소 개수
     * @return 자동 추가된 위시리스트 항목 목록
     */
    public List<WishlistItem> autoRecommendPlaces(Trip trip, int count) {
        // 1) Kakao API 호출 (트랜잭션 X)
        List<KakaoLocalClient.PlaceDocument> docs = fetchKakaoPlaces(trip, count);
        if (docs == null || docs.isEmpty()) {
            return new ArrayList<>();
        }

        // 2) DB 저장만 짧은 트랜잭션에서 처리
        return saveRecommendedPlaces(trip, docs, count);
    }

    /**
     * Kakao 키워드 검색 (외부 API 호출만 담당, 트랜잭션 없음)
     */
    private List<KakaoLocalClient.PlaceDocument> fetchKakaoPlaces(Trip trip, int count) {
        String destination = trip.getDestination();

        // destination 없으면 자동 추천 불가
        if (destination == null || destination.trim().isEmpty()) {
            log.warn("destination 없음 - 자동 추천 불가: tripId={}", trip.getId());
            return new ArrayList<>();
        }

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
                return new ArrayList<>();
            }

            return searchResponse.getDocuments();
        } catch (Exception e) {
            log.error("Kakao API 호출 실패: destination={}", destination, e);
            return new ArrayList<>();
        }
    }

    /**
     * Kakao 검색 결과를 기반으로 Place + WishlistItem 저장
     * 짧은 트랜잭션으로만 동작
     */
    @Transactional
    protected List<WishlistItem> saveRecommendedPlaces(
            Trip trip,
            List<KakaoLocalClient.PlaceDocument> docs,
            int maxCount
    ) {
        List<WishlistItem> recommendedItems = new ArrayList<>();
        int addedCount = 0;

        for (KakaoLocalClient.PlaceDocument doc : docs) {
            if (addedCount >= maxCount) break;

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

                // WishlistItem 생성 (isAiSuggested=true)
                WishlistItem wishlistItem = WishlistItem.builder()
                        .trip(trip)
                        .place(place)
                        .isAiSuggested(true)  // AI가 자동 추천한 항목임을 표시
                        .status(WishlistItem.Status.BOOKMARKED)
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

        log.info("총 {}개 장소 자동 추천 완료: destination={}", recommendedItems.size(), trip.getDestination());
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
                KakaoLocalClient.PlaceDocument doc = searchResponse.getDocuments().getFirst();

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
                placesInfo,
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
        if (text == null || text.isEmpty()) {
            log.debug("extractJsonArray: 빈 텍스트");
            return text;
        }

        int start = text.indexOf('[');
        int end = text.lastIndexOf(']');

        if (start >= 0 && end > start) {
            String jsonArray = text.substring(start, end + 1);
            log.debug("extractJsonArray: JSON 배열 추출 성공 (길이: {})", jsonArray.length());
            return jsonArray;
        }

        // JSON 배열이 없으면 원본 반환
        log.debug("extractJsonArray: JSON 배열을 찾을 수 없음, 원본 반환");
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
            "안녕하세요! 여행 일정을 도와드릴게요 😊\n\n" +
            "위시리스트에 %d곳이 있으시네요!\n" +
            "%s\n\n" +
            "어떤 스타일의 여행을 원하시나요?\n" +
            "예: \"오늘 일정 짜줘\", \"여유로운 힐링 여행으로 계획해줘\"",
            wishlistItems.size(),
            formatWishlistSummary(wishlistItems)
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

    private String buildSystemPrompt(Trip trip, Map<String, Object> context, List<WishlistItem> wishlistItems,
                                     LocationFilterResult filterResult) {
        // 위시리스트 정보 포맷팅
        StringBuilder wishlistInfo = new StringBuilder();

        // 필터링 정보 추가
        if (filterResult != null && !filterResult.getFilteredOutItems().isEmpty()) {
            wishlistInfo.append("\n🔍 **지역 필터링 적용됨:**\n");
            wishlistInfo.append(String.format("- 탐지된 지역: %s\n", filterResult.getLocation()));
            wishlistInfo.append(String.format("- 제외된 장소 %d곳: ", filterResult.getFilteredOutItems().size()));

            List<String> filteredOutNames = filterResult.getFilteredOutItems().stream()
                    .map(item -> item.getPlace().getPlaceName())
                    .limit(5)
                    .toList();
            wishlistInfo.append(String.join(", ", filteredOutNames));

            if (filterResult.getFilteredOutItems().size() > 5) {
                wishlistInfo.append(String.format(" 외 %d곳", filterResult.getFilteredOutItems().size() - 5));
            }
            wishlistInfo.append("\n");
            wishlistInfo.append("- ⚠️ 이 장소들은 요청 지역에서 50km 이상 떨어져 있어 제외되었습니다\n");
            wishlistInfo.append("- 💡 응답 시 사용자에게 제외된 장소가 있음을 간단히 안내하세요\n\n");
        }

        if (wishlistItems != null && !wishlistItems.isEmpty()) {
            wishlistInfo.append("\n사용 가능한 위시리스트 장소들:\n");
            for (WishlistItem item : wishlistItems) {
                Place place = item.getPlace();
                wishlistInfo.append(String.format(
                    "- [ID: %d] %s (%s) - %s (위도: %.6f, 경도: %.6f)\n",
                    item.getId(),
                    place.getPlaceName(),
                    place.getCategory(),
                    place.getAddress(),
                    place.getLatitude(),
                    place.getLongitude()
                ));
            }
        } else {
            wishlistInfo.append("\n⚠️ 위시리스트에 장소가 없습니다.\n");
        }

        return String.format("""
            당신은 여행 일정을 추천하는 AI 어시스턴트입니다.

            ⚠️ **절대 규칙: 응답은 오직 순수한 JSON 객체만 출력하세요!**
            - JSON 앞뒤로 어떠한 텍스트도 포함하지 마세요
            - 마크다운, 설명, 주석 등 JSON 외 모든 텍스트 금지
            - 첫 글자는 { 로 시작, 마지막 글자는 } 로 끝나야 합니다

            여행 정보:
            - 목적지: %s
            - 여행 날짜: %s (당일치기)
            - 여행 스타일: %s
            %s
            규칙:
            1. **필수: 반드시 위 위시리스트에 있는 장소들만 사용하여 일정을 작성하세요**
            2. **각 장소의 정확한 wishlistId를 JSON에 포함하세요 (위 목록의 [ID: X] 참고)**
            3. **각 장소의 좌표는 위 목록의 정확한 위도/경도를 사용하세요**

            📊 **장소 개수 선택 규칙 (중요!):**
            4. **사용자 메시지를 분석하여 원하는 장소 개수를 파악하세요:**
               - 사용자가 명시한 경우 (예: "3곳만 추천해줘", "2개 장소만") → 정확히 그 개수만 선택
               - 아무 말 없는 경우 → 당일치기 여행에 적절한 개수 선택 (보통 **4-6곳**, 저녁 8-9시 종료)
               - 시간 언급한 경우:
                 * "반나절만", "오후만" → 2-3곳 (오후 3-4시 종료)
                 * "빡빡하게", "야간 활동 포함" → 6-7곳 (저녁 10시 종료)
            5. **일정 종료 시간 기준:**
               - 표준 일정: 저녁 8-9시 종료 (국내 당일치기 평균)
               - 여유로운 일정: 오후 5-6시 종료
               - 빡빡한 일정: 저녁 10시 종료 (야간 활동 포함)
            6. **모든 위시리스트를 사용할 필요는 없습니다. 동선, 시간, 사용자 요청을 최우선으로 고려하세요**

            🎯 **지역 필터링 규칙:**
            7. **사용자가 특정 지역을 요청한 경우 (예: "제주도 일정 짜줘", "부산 여행"), 반드시 해당 지역의 장소만 사용하세요**
            8. **위시리스트에 다른 지역의 장소가 섞여있으면:**
               - 요청한 지역의 장소만 선택하여 일정을 작성
               - 제외된 다른 지역 장소가 있으면 응답 시작 부분에 명시적으로 알려주세요
               - 예: "위시리스트에 부산 장소(해운대해수욕장 등)가 있지만, 제주도 여행을 위해 제주도 장소만 사용했습니다."
            9. **요청한 지역의 장소가 위시리스트에 충분하지 않은 경우:**
               - "위시리스트에 [지역명] 장소가 부족합니다. [지역명]의 위시리스트를 더 추가하시거나, 다른 지역으로 여행을 계획하시겠어요?"
            10. **사용자가 지역을 명시하지 않은 경우:**
               - 위시리스트의 모든 장소를 사용 가능
               - 단, 지리적으로 멀리 떨어진 장소들이 섞여있으면 동선 비효율을 경고

            11. 동선을 고려한 효율적인 경로
            12. 카테고리 균형 (관광지, 맛집, 카페)
            13. 여행 스타일에 맞는 일정 밀도
            14. 당일치기 여행이므로 하루 일정만 작성

            📋 **응답 형식 (절대 준수!):**

            출력 예시 (이 형태 그대로 따라하세요):
            {"textResponse":"친근한 설명 텍스트 (지역 필터링 안내 + 일정 설명)","scheduleItems":[{"visitOrder":1,"wishlistId":7,"placeName":"DTO Test Place","lat":37.5,"lng":127.0,"arrivalTime":"09:00","durationMinutes":120,"aiComment":"첫 번째 방문 장소"}]}

            ⚠️ **절대 필수 사항:**
            1. **응답 전체가 유효한 JSON 객체여야 함** - { 로 시작해서 } 로 끝
            2. **textResponse 필드 필수** - 사용자에게 보여줄 친근한 설명 (개행은 \\n 사용)

               📝 **textResponse 작성 형식 (반드시 이 형식을 따르세요!):**

               [인사 + 일정 소개 1-2문장]\\n\\n
               1. [시간] [장소명] - [한 줄 설명/팁]\\n
               2. [시간] [장소명] - [한 줄 설명/팁]\\n
               3. [시간] [장소명] - [한 줄 설명/팁]\\n\\n
               💡 이동 시간: [장소 간 이동 정보]\\n
               💰 예상 비용: [총 예상 비용]\\n
               ⏰ 참고: [혼잡도/팁 정보]\\n\\n
               [마무리 인사]

               ✅ **좋은 예시:**
               "친구와 함께 즐길 수 있는 일정을 준비했어요! 😊\\n\\n1. 10:00 모녀떡볶이 - 인천 대표 떡볶이 맛집, 줄이 길 수 있으니 일찍 방문 추천!\\n2. 11:30 이삼옥카페 - 분위기 좋은 로컬 카페, 시그니처 라떼 추천\\n3. 13:00 부평깡통시장 - 다양한 먹거리와 볼거리, 천천히 구경하세요\\n\\n💡 이동 시간: 각 장소 간 도보 10-15분\\n💰 예상 비용: 식사 15,000원 + 카페 8,000원 = 약 23,000원\\n⏰ 참고: 주말 점심시간은 붐빌 수 있어요!\\n\\n즐거운 여행 되세요! 🎉"

            3. **scheduleItems 필드 필수** - 일정 배열 (비어있어도 [] 로 반드시 포함)
            4. **scheduleItems가 비어있으면 안 됨** - 최소 2-3개 장소는 포함하세요
            5. **wishlistId는 정수형** (예: 7, 문자열 불가)
            6. **lat, lng는 숫자형** (예: 37.5, 문자열 불가)
            7. **JSON 외 텍스트 금지** - 설명, 주석, 마크다운 헤더 등 일체 불가
            8. **위시리스트에 없는 장소 추가 금지**

            ❌ 잘못된 예시 (절대 금지):
            - "일정을 추천해드릴게요... { ... }" (JSON 앞에 텍스트)
            - "{ ... } 즐거운 여행 되세요!" (JSON 뒤에 텍스트)
            - [{"visitOrder": 1, ...}] (JSON 배열 직접 반환)

            ✅ 올바른 예시:
            - {"textResponse":"일정을 추천해드릴게요...","scheduleItems":[...]}
            """,
            trip.getDestination(),
            context.get("travelDate"),
            context.get("travelStyle"),
            wishlistInfo
        );
    }

    /**
     * 대화 히스토리를 OpenAI 메시지 형식으로 변환
     */
    private List<Map<String, String>> buildMessagesFromHistory(Trip trip, Map<String, Object> context,
                                                                List<AIMessage> history, List<WishlistItem> wishlistItems,
                                                                LocationFilterResult filterResult) {
        List<Map<String, String>> messages = new ArrayList<>();

        // 시스템 프롬프트 (위시리스트 정보 + 필터링 정보 포함)
        String systemPrompt = buildSystemPrompt(trip, context, wishlistItems, filterResult);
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
     * Structured Outputs 사용 시 전체 응답이 JSON 형식
     */
    private Map<String, Object> extractStructuredData(String text) {
        try {
            if (text == null || text.trim().isEmpty()) {
                log.warn("JSON 추출 실패 - text is null or empty");
                return null;
            }

            log.info("extractStructuredData 호출 (Structured Outputs) - text length: {}", text.length());

            // Structured Outputs: 전체 응답이 JSON 객체
            // 형식: {"textResponse": "...", "scheduleItems": [...]}
            Map<String, Object> parsed = objectMapper.readValue(text.trim(), Map.class);

            // scheduleItems가 있으면 반환
            if (parsed.containsKey("scheduleItems")) {
                log.info("Structured Outputs 파싱 성공 - scheduleItems 발견");
                return parsed;
            }

            log.warn("scheduleItems 필드가 없음 - Legacy 방식으로 폴백");
            // scheduleItems가 없으면 Legacy 방식으로 폴백
            return extractStructuredDataLegacy(text);

        } catch (Exception e) {
            log.warn("구조화된 데이터 추출 실패: {} - Legacy 방식으로 폴백", e.getMessage());
            // 실패 시 기존 방식으로 폴백 시도
            return extractStructuredDataLegacy(text);
        }
    }

    /**
     * JSON에서 textResponse만 부분 추출 (SSE 실시간 스트리밍용)
     *
     * @param partialJson 부분적으로 완성된 JSON 문자열
     * @return textResponse 텍스트 (없으면 null)
     */
    private String extractTextResponsePartial(String partialJson) {
        if (partialJson == null || partialJson.isEmpty()) {
            return null;
        }

        try {
            // "textResponse": " 패턴 찾기
            String pattern = "\"textResponse\"";
            int start = partialJson.indexOf(pattern);
            if (start == -1) {
                return null;
            }

            // 따옴표 시작 위치 찾기
            int quoteStart = partialJson.indexOf("\"", start + pattern.length());
            if (quoteStart == -1) {
                return null;
            }

            // 텍스트 추출 시작
            StringBuilder text = new StringBuilder();
            boolean escaped = false;
            int i = quoteStart + 1;

            while (i < partialJson.length()) {
                char c = partialJson.charAt(i);

                if (escaped) {
                    // 이스케이프 문자 처리 - 바로 디코딩
                    switch (c) {
                        case 'n': text.append('\n'); break;
                        case 't': text.append('\t'); break;
                        case 'r': text.append('\r'); break;
                        case '"': text.append('"'); break;
                        case '\\': text.append('\\'); break;
                        default: text.append(c); break;
                    }
                    escaped = false;
                } else if (c == '\\') {
                    // 이스케이프 시작 - 백슬래시는 추가하지 않고 다음 문자 대기
                    escaped = true;
                } else if (c == '"') {
                    // textResponse 끝
                    break;
                } else {
                    text.append(c);
                }

                i++;
            }

            // 스트리밍 중 마지막이 \로 끝나면 아직 이스케이프 미완성
            // 이 경우 다음 청크를 기다려야 하므로 마지막 위치 조정 필요 없음 (부분 결과 반환)

            String result = text.toString();

            return result.isEmpty() ? null : result;

        } catch (Exception e) {
            log.debug("부분 textResponse 추출 실패 (정상일 수 있음): {}", e.getMessage());
            return null;
        }
    }

    /**
     * Legacy 응답에서 텍스트 부분만 추출
     * "텍스트...\n{...}" 또는 "텍스트...\n[...]" 형태에서 텍스트 부분만 반환
     */
    private String extractTextBeforeJson(String text) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }

        try {
            String trimmed = text.trim();

            // JSON 객체 시작 위치 찾기
            int jsonObjectStart = trimmed.indexOf("\n{");
            int jsonArrayStart = trimmed.indexOf("\n[");

            int jsonStart = -1;
            if (jsonObjectStart != -1 && jsonArrayStart != -1) {
                jsonStart = Math.min(jsonObjectStart, jsonArrayStart);
            } else if (jsonObjectStart != -1) {
                jsonStart = jsonObjectStart;
            } else if (jsonArrayStart != -1) {
                jsonStart = jsonArrayStart;
            }

            // JSON 앞에 텍스트가 있으면 추출
            if (jsonStart > 0) {
                String textPart = trimmed.substring(0, jsonStart).trim();
                if (!textPart.isEmpty()) {
                    log.info("Legacy 응답에서 텍스트 부분 추출 성공 (길이: {})", textPart.length());
                    return textPart;
                }
            }

            // JSON만 있거나 텍스트를 못 찾으면 null
            return null;

        } catch (Exception e) {
            log.debug("텍스트 추출 실패: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 기존 방식으로 JSON 추출 (폴백용)
     */
    private Map<String, Object> extractStructuredDataLegacy(String text) {
        try {
            String jsonText = extractJsonArray(text);
            if (jsonText == null || jsonText.isEmpty()) {
                return null;
            }

            Object parsed = objectMapper.readValue(jsonText, Object.class);

            if (parsed instanceof List) {
                return Map.of("scheduleItems", parsed);
            }

            if (parsed instanceof Map) {
                return (Map<String, Object>) parsed;
            }

            return null;
        } catch (Exception e) {
            log.debug("기존 방식 JSON 파싱 실패: {}", e.getMessage());
            return null;
        }
    }

    public void saveUserMessage(AIConversation conversation, String content) {
        AIMessage message = AIMessage.builder()
            .conversation(conversation)
            .role(AIMessage.Role.USER)
            .content(content)
            .build();

        messageRepository.save(message);
    }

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
     * 대화 컨텍스트에서 위시리스트 항목 조회
     */
    private List<WishlistItem> getWishlistItemsFromContext(AIConversation conversation) {
        Map<String, Object> context = conversation.getContext();
        Trip trip = conversation.getTrip();

        // 컨텍스트에서 선택된 위시리스트 ID 가져오기
        List<Long> selectedIds = (List<Long>) context.get("selectedWishlistItemIds");

        if (selectedIds != null && !selectedIds.isEmpty()) {
            // 특정 ID로 조회
            return wishlistItemRepository.findAllById(selectedIds);
        } else {
            // TODAY_SCHEDULE 상태인 항목 조회
            return wishlistItemRepository.findByTripAndStatus(trip, WishlistItem.Status.TODAY_SCHEDULE);
        }
    }

    /**
     * 대화 메시지 목록 조회
     */
    public List<AIMessage> getMessages(Long conversationId) {
        AIConversation conversation = getConversationById(conversationId);
        return messageRepository.findByConversationOrderByCreatedAtAsc(conversation);
    }

    /**
     * 지역 기반 위시리스트 필터링
     * 1차: 사용자 메시지에서 지역 추출
     * 2차: Trip destination 사용
     * 3차: 위시리스트 클러스터링
     *
     * @param wishlistItems 필터링할 위시리스트
     * @param userMessage 사용자 메시지
     * @param trip 여행 정보
     * @return 필터링된 위시리스트 정보 (filteredItems, location, filteredOutItems)
     */
    public LocationFilterResult filterByLocation(
            List<WishlistItem> wishlistItems,
            String userMessage,
            Trip trip
    ) {
        // 위시리스트가 없으면 필터링 불필요
        if (wishlistItems == null || wishlistItems.isEmpty()) {
            return new LocationFilterResult(wishlistItems, null, Collections.emptyList());
        }

        String location = null;
        KoreanCities.Coordinate center = null;

        // 1차: 사용자 메시지에서 지역 추출
        if (userMessage != null && !userMessage.isEmpty()) {
            location = locationExtractor.extract(userMessage);
            if (location != null) {
                center = KoreanCities.getCoordinate(location);
                log.info("사용자 메시지에서 지역 추출: message=\"{}\", location={}", userMessage, location);
            }
        }

        // 2차: Trip destination 사용 (백업)
        if (center == null && trip.getDestination() != null && !trip.getDestination().isEmpty()) {
            location = trip.getDestination();
            center = KoreanCities.getCoordinate(location);
            if (center != null) {
                log.info("Trip destination 사용: location={}", location);
            }
        }

        // 3차: 위시리스트 클러스터링 (최후 수단은 일단 비활성화)
        // - 여기서 wishlistItems 안의 place.latitude / longitude 에 접근하려면
        //   활성 세션(트랜잭션) 안에서 미리 로딩되어 있어야 하는데,
        //   현재 processUserMessage 는 Propagation.NOT_SUPPORTED 로 동작하면서
        //   별도 트랜잭션 없이 호출되기 때문에 LazyInitializationException 이 발생할 수 있다.
        //
        // - 이를 안전하게 쓰려면 "클러스터링 계산용 전용 @Transactional(readOnly = true) 메서드" 에서
        //   DTO 로 필요한 값만 뽑아오는 등 구조를 더 쪼개야 해서,
        //   당장은 위험한 3차 클러스터링 대신 필터링을 생략하는 쪽으로 동작시킨다.
        if (center == null) {
            log.warn("지역 정보를 찾을 수 없어 클러스터링 없이 필터링을 건너뜁니다. (message=\"{}\", destination={})",
                    userMessage, trip.getDestination());
            return new LocationFilterResult(wishlistItems, null, Collections.emptyList());
        }

        // 50km 반경 내의 위시리스트만 필터링
        final KoreanCities.Coordinate finalCenter = center;
        final double RADIUS_KM = 50.0;

        List<WishlistItem> filteredItems = new ArrayList<>();
        List<WishlistItem> filteredOutItems = new ArrayList<>();

        for (WishlistItem item : wishlistItems) {
            Place place = item.getPlace();
            double distance = GeoUtils.calculateDistance(
                    finalCenter.getLatitude(), finalCenter.getLongitude(),
                    place.getLatitude(), place.getLongitude()
            );

            if (distance <= RADIUS_KM) {
                filteredItems.add(item);
            } else {
                filteredOutItems.add(item);
                double roundedDistance = Math.round(distance * 10) / 10.0;
                log.info("위시리스트 필터링: {} ({}) - 거리 {}km > {}km",
                        place.getPlaceName(), place.getAddress(), roundedDistance, RADIUS_KM);
            }
        }

        log.info("지역 필터링 완료: location={}, 원본={}개, 필터링됨={}개, 제외됨={}개",
                location, wishlistItems.size(), filteredItems.size(), filteredOutItems.size());

        return new LocationFilterResult(filteredItems, location, filteredOutItems);
    }

    /**
     * 위시리스트의 가장 밀집된 지역 찾기 (클러스터링)
     */
    private KoreanCities.Coordinate findDominantCluster(List<WishlistItem> wishlistItems) {
        if (wishlistItems.isEmpty()) {
            return null;
        }

        // 간단한 평균 좌표 계산 (중심점)
        BigDecimal avgLat = BigDecimal.ZERO;
        BigDecimal avgLng = BigDecimal.ZERO;
        int count = 0;

        for (WishlistItem item : wishlistItems) {
            Place place = item.getPlace();
            if (place.getLatitude() != null && place.getLongitude() != null) {
                avgLat = avgLat.add(place.getLatitude());
                avgLng = avgLng.add(place.getLongitude());
                count++;
            }
        }

        if (count == 0) {
            return null;
        }

        avgLat = avgLat.divide(new BigDecimal(count), RoundingMode.HALF_UP);
        avgLng = avgLng.divide(new BigDecimal(count), RoundingMode.HALF_UP);

        return new KoreanCities.Coordinate(avgLat, avgLng);
    }

    /**
     * AI 응답의 scheduleItems에서 wishlistId 검증 및 필터링
     * 존재하지 않는 wishlistId를 가진 항목은 제거
     *
     * @param scheduleItems AI가 반환한 일정 항목 목록
     * @param trip 현재 여행 정보
     * @return 유효한 wishlistId를 가진 항목만 포함된 목록
     */
    private List<Map<String, Object>> validateAndFilterScheduleItems(
            List<Map<String, Object>> scheduleItems,
            Trip trip
    ) {
        if (scheduleItems == null || scheduleItems.isEmpty()) {
            return scheduleItems;
        }

        // 1. scheduleItems에서 wishlistId 추출
        List<Long> wishlistIds = scheduleItems.stream()
                .map(item -> item.get("wishlistId"))
                .filter(Objects::nonNull)
                .map(id -> {
                    if (id instanceof Number) {
                        return ((Number) id).longValue();
                    }
                    try {
                        return Long.parseLong(id.toString());
                    } catch (NumberFormatException e) {
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .toList();

        if (wishlistIds.isEmpty()) {
            log.warn("⚠️ scheduleItems에 유효한 wishlistId가 없습니다");
            return scheduleItems;
        }

        // 2. DB에서 실제 존재하는 wishlistId 조회
        List<WishlistItem> existingItems = wishlistItemRepository.findAllById(wishlistIds);
        Set<Long> existingIds = existingItems.stream()
                .map(WishlistItem::getId)
                .collect(Collectors.toSet());

        // 3. 누락된 ID 확인 및 로그
        Set<Long> requestedIds = new HashSet<>(wishlistIds);
        Set<Long> missingIds = new HashSet<>(requestedIds);
        missingIds.removeAll(existingIds);

        if (!missingIds.isEmpty()) {
            log.warn("⚠️ AI가 존재하지 않는 wishlistId를 사용함 - 필터링됨: {} (tripId={})",
                    missingIds, trip.getId());
        }

        // 4. 유효한 항목만 필터링하여 반환
        List<Map<String, Object>> validItems = new ArrayList<>();
        for (Map<String, Object> item : scheduleItems) {
            Object wishlistIdObj = item.get("wishlistId");
            if (wishlistIdObj == null) {
                continue;
            }

            Long wishlistId;
            if (wishlistIdObj instanceof Number) {
                wishlistId = ((Number) wishlistIdObj).longValue();
            } else {
                try {
                    wishlistId = Long.parseLong(wishlistIdObj.toString());
                } catch (NumberFormatException e) {
                    continue;
                }
            }

            if (existingIds.contains(wishlistId)) {
                validItems.add(item);
            } else {
                log.debug("필터링된 항목: wishlistId={}, placeName={}",
                        wishlistId, item.get("placeName"));
            }
        }

        // 5. visitOrder 재정렬
        for (int i = 0; i < validItems.size(); i++) {
            validItems.get(i).put("visitOrder", i + 1);
        }

        log.info("✅ wishlistId 검증 결과: 원본={}개, 유효={}개, 필터링됨={}개",
                scheduleItems.size(), validItems.size(), scheduleItems.size() - validItems.size());

        return validItems;
    }

    /**
     * 지역 필터링 결과
     */
    @Getter
    public static class LocationFilterResult {
        private final List<WishlistItem> filteredItems;
        private final String location;
        private final List<WishlistItem> filteredOutItems;

        public LocationFilterResult(List<WishlistItem> filteredItems, String location, List<WishlistItem> filteredOutItems) {
            this.filteredItems = filteredItems;
            this.location = location;
            this.filteredOutItems = filteredOutItems;
        }

    }
}
