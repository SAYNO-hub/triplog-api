package com.triplog.domain.ai;

import com.triplog.dto.AIConversationStartRequest;
import com.triplog.dto.AIScheduleRecommendRequest;
import com.triplog.dto.PlaceRecommendationRequest;
import com.triplog.dto.RecommendedPlaceDto;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/trips/{tripId}/ai")
@RequiredArgsConstructor
@Tag(
        name = "AI Services",
        description = "AI 장소 추천 · 일정 추천 · 트립노트 생성 API"
)
public class AIController {

    private final AIService aiService;

    /**
     * AI 대화 시작
     * POST /api/trips/{tripId}/ai/conversations
     */
    @PostMapping("/conversations")
    public ResponseEntity<Map<String, Object>> startConversation(
        @PathVariable Long tripId,
        @RequestBody(required = false) AIConversationStartRequest request
    ) {
        log.info("AI 대화 시작: tripId={}", tripId);

        // 선택된 위시리스트 ID 추출
        List<Long> selectedWishlistIds = request != null ? request.getSelectedWishlistIds() : null;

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

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * 사용자 메시지 전송 및 AI 응답 (SSE 스트리밍)
     * GET /api/trips/{tripId}/ai/conversations/{conversationId}/stream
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
     * GET /api/trips/{tripId}/ai/conversations/{conversationId}/messages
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
<<<<<<< Updated upstream
     * POST /api/trips/{tripId}/ai/conversations/{conversationId}/apply-schedules
=======
     * POST /api/trips/{tripId}/ai/conversations/{conversationId}/apply-schedule
>>>>>>> Stashed changes
     */
    @PostMapping("/conversations/{conversationId}/apply-schedules")
    public ResponseEntity<Map<String, Object>> applySchedule(
        @PathVariable Long tripId,
        @PathVariable Long conversationId
    ) {
        log.info("AI 일정 확정: tripId={}, conversationId={}", tripId, conversationId);

        aiService.applySchedule(conversationId);

        Map<String, Object> response = new HashMap<>();
        response.put("conversationId", conversationId);
        response.put("message", "일정이 확정되었습니다");

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * AI 일정 추천 요청 (raw)
<<<<<<< Updated upstream
     * POST /api/trips/{tripId}/ai/recommend-schedules
=======
     * POST /api/trips/{tripId}/ai/recommend-schedule
>>>>>>> Stashed changes
     */
    @PostMapping("/recommend-schedules")
    public ResponseEntity<Map<String, Object>> recommendSchedule(
        @PathVariable Long tripId,
        @RequestBody AIScheduleRecommendRequest request
    ) {
        log.info("AI 일정 추천 요청: tripId={}, wishlistIds={}, prompt={}",
            tripId, request.getWishlistIds(), request.getPrompt());

        // AI 일정 추천 서비스 호출
        Map<String, Object> response = aiService.recommendSchedule(
            tripId,
            request.getWishlistIds(),
            request.getPrompt()
        );

        return ResponseEntity.ok(response);
    }

    /**
     * AI 장소 추천
     * POST /api/trips/{tripId}/ai/recommend-places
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
<<<<<<< Updated upstream
=======

    /**
     * AI 트립노트 생성 요청 (비동기)
     * POST /api/trips/{tripId}/ai/tripnote
     */
    @Operation(
        summary = "AI 트립노트 생성",
        description = "여행 일정과 사진을 기반으로 AI가 트립노트(여행 기록)를 자동으로 생성합니다. 비동기 처리되며 작업 키를 반환합니다."
    )
    @PostMapping("/tripnote")
    public ResponseEntity<Map<String, Object>> createTripnote(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "트립노트 생성 요청 정보", required = true) @RequestBody AITripnoteRequest request
    ) {
        log.info("AI 트립노트 생성 요청: tripId={}, date={}, scheduleIds={}, photoIds={}",
            tripId, request.getDate(), request.getScheduleIds(), request.getPhotoIds());

        // TODO: AI 트립노트 생성 로직 구현
        Map<String, Object> response = new HashMap<>();
        response.put("jobKey", "job-" + System.currentTimeMillis());

        return ResponseEntity.status(202).body(response);
    }

>>>>>>> Stashed changes
}
