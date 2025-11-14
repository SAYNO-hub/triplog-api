package com.triplog.domain.ai;

import com.triplog.dto.AIConversationStartRequest;
import com.triplog.dto.AIScheduleRecommendRequest;
import com.triplog.dto.AITripnoteRequest;
import com.triplog.dto.PlaceRecommendationRequest;
import com.triplog.dto.RecommendedPlaceDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/trip/{tripId}/ai")
@RequiredArgsConstructor
public class AIController {

    private final AIService aiService;

    /**
     * AI 대화 시작
     * POST /api/trip/{tripId}/ai/conversations
     */
    @PostMapping("/conversations")
    public ResponseEntity<Map<String, Object>> startConversation(
        @PathVariable Long tripId,
        @RequestBody(required = false) AIConversationStartRequest request
    ) {
        log.info("AI 대화 시작: tripId={}", tripId);

        // 선택된 위시리스트 ID 추출 및 변환
        List<Long> selectedWishlistIds = request != null && request.getSelectedWishlistIds() != null ?
            request.getSelectedWishlistIds().stream()
                .map(Long::parseLong)
                .collect(Collectors.toList()) : null;

        AIConversation conversation = aiService.startConversation(tripId, selectedWishlistIds);

        // 초기 메시지 조회
        List<AIMessage> messages = aiService.getMessages(conversation.getId());

        Map<String, Object> response = new HashMap<>();
        response.put("conversationId", conversation.getId());
        response.put("status", conversation.getStatus().name());

        if (!messages.isEmpty()) {
            Map<String, Object> initialMessage = new HashMap<>();
            initialMessage.put("role", messages.get(0).getRole().name());
            initialMessage.put("content", messages.get(0).getContent());
            response.put("initialMessage", initialMessage);
        } else {
            response.put("initialMessage", null);
        }

        return ResponseEntity.ok(response);
    }

    /**
     * 사용자 메시지 전송 및 AI 응답 (SSE 스트리밍)
     * GET /api/trip/{tripId}/ai/conversations/{conversationId}/stream
     */
    @GetMapping(value = "/conversations/{conversationId}/stream",
               produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamAIResponse(
        @PathVariable Long tripId,
        @PathVariable Long conversationId,
        @RequestParam String message
    ) {
        log.info("AI 스트리밍 시작: conversationId={}, message={}", conversationId, message);

        SseEmitter emitter = new SseEmitter(60000L); // 60초 타임아웃

        // 비동기 처리
        aiService.processUserMessage(conversationId, message, (event) -> {
            try {
                String eventType = (String) event.get("type");
                Object eventData = event.get("data");

                emitter.send(SseEmitter.event()
                    .name(eventType)
                    .data(eventData));

                // 완료 또는 에러 시 emitter 종료
                if ("completed".equals(eventType) || "error".equals(eventType)) {
                    emitter.complete();
                }

            } catch (IOException e) {
                log.error("SSE 전송 실패", e);
                emitter.completeWithError(e);
            }
        });

        // 타임아웃 또는 에러 핸들링
        emitter.onTimeout(() -> {
            log.warn("SSE 타임아웃: conversationId={}", conversationId);
            emitter.complete();
        });

        emitter.onError((e) -> {
            log.error("SSE 에러: conversationId={}", conversationId, e);
        });

        return emitter;
    }

    /**
     * 대화 메시지 목록 조회
     * GET /api/trip/{tripId}/ai/conversations/{conversationId}/messages
     */
    @GetMapping("/conversations/{conversationId}/messages")
    public ResponseEntity<Map<String, Object>> getMessages(
        @PathVariable Long tripId,
        @PathVariable Long conversationId
    ) {
        log.info("대화 메시지 조회: conversationId={}", conversationId);

        List<AIMessage> messages = aiService.getMessages(conversationId);

        List<Map<String, Object>> messageList = messages.stream()
            .map(msg -> {
                Map<String, Object> map = new HashMap<>();
                map.put("id", msg.getId());
                map.put("role", msg.getRole().name());
                map.put("content", msg.getContent());
                map.put("createdAt", msg.getCreatedAt().toString());
                return map;
            })
            .toList();

        Map<String, Object> response = new HashMap<>();
        response.put("messages", messageList);
        return ResponseEntity.ok(response);
    }

    /**
     * AI 일정 확정 (Schedule에 저장)
     * POST /api/trip/{tripId}/ai/conversations/{conversationId}/apply-schedule
     */
    @PostMapping("/conversations/{conversationId}/apply-schedule")
    public ResponseEntity<Map<String, Object>> applySchedule(
        @PathVariable Long tripId,
        @PathVariable Long conversationId
    ) {
        log.info("AI 일정 확정: tripId={}, conversationId={}", tripId, conversationId);

        aiService.applySchedule(conversationId);

        Map<String, Object> response = new HashMap<>();
        response.put("conversationId", conversationId);
        response.put("message", "일정이 확정되었습니다");

        return ResponseEntity.ok(response);
    }

    /**
     * AI 일정 추천 요청 (raw)
     * POST /api/trip/{tripId}/ai/recommend-schedule
     */
    @PostMapping("/recommend-schedule")
    public ResponseEntity<Map<String, Object>> recommendSchedule(
        @PathVariable Long tripId,
        @RequestBody AIScheduleRecommendRequest request
    ) {
        log.info("AI 일정 추천 요청: tripId={}, requestTripId={}, wishlistIds={}, prompt={}",
            tripId, request.getTripId(), request.getWishlistIds(), request.getPrompt());

        // TODO: AI 일정 추천 로직 구현
        Map<String, Object> response = new HashMap<>();
        response.put("itineraryRawId", "temp-raw-" + System.currentTimeMillis());
        response.put("rawText", "1일차: 오전 9시 출발 → 해운대 → 광안리\n2일차: 자갈치시장 → 송정 (구현 예정)");
        response.put("rawJson", new HashMap<>());
        response.put("used", false);

        return ResponseEntity.ok(response);
    }

    /**
     * AI 장소 추천
     * POST /api/trip/{tripId}/ai/recommend-places
     */
    @PostMapping("/recommend-places")
    public ResponseEntity<List<RecommendedPlaceDto>> recommendPlaces(
        @PathVariable Long tripId,
        @RequestBody @Valid PlaceRecommendationRequest request
    ) {
        log.info("AI 장소 추천 요청: tripId={}, location={}, count={}",
            tripId, request.getLocation(), request.getCount());

        List<RecommendedPlaceDto> recommendations =
            aiService.recommendPlaces(request.getLocation(), request.getCount());

        return ResponseEntity.ok(recommendations);
    }

    /**
     * AI 트립노트 생성 요청 (비동기)
     * POST /api/trip/{tripId}/ai/tripnote
     */
    @PostMapping("/tripnote")
    public ResponseEntity<Map<String, Object>> createTripnote(
        @PathVariable Long tripId,
        @RequestBody AITripnoteRequest request
    ) {
        log.info("AI 트립노트 생성 요청: tripId={}, date={}, scheduleIds={}, photoIds={}",
            tripId, request.getDate(), request.getScheduleIds(), request.getPhotoIds());

        // TODO: AI 트립노트 생성 로직 구현
        Map<String, Object> response = new HashMap<>();
        response.put("jobKey", "job-" + System.currentTimeMillis());

        return ResponseEntity.status(202).body(response);
    }

}
