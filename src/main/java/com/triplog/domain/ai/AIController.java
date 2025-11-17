package com.triplog.domain.ai;

import com.triplog.domain.ai.dto.AIConversationStartRequest;
import com.triplog.domain.ai.dto.AIScheduleRecommendRequest;
import com.triplog.domain.ai.dto.AITripnoteRequest;
import com.triplog.domain.ai.dto.PlaceRecommendationRequest;
import com.triplog.domain.ai.dto.RecommendedPlaceDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
import java.util.stream.Collectors;

@Tag(name = "AI", description = "AI 추천 및 대화 API (OpenAI GPT)")
@Slf4j
@RestController
@RequestMapping("/api/trips/{tripId}/ai")
@RequiredArgsConstructor
public class AIController {

    private final AIService aiService;

    /**
     * AI 대화 시작
     * POST /api/trip/{tripId}/ai/conversations
     */
    @Operation(
        summary = "AI 대화 시작",
        description = "AI와의 새로운 대화 세션을 시작합니다. 위시리스트 항목을 선택하여 해당 장소들을 기반으로 일정을 추천받을 수 있습니다."
    )
    @PostMapping("/conversations")
    public ResponseEntity<Map<String, Object>> startConversation(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "대화 시작 요청 정보 (선택된 위시리스트 ID 목록)") @RequestBody(required = false) AIConversationStartRequest request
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
     * GET /api/trip/{tripId}/ai/conversations/{conversationId}/stream
     */
    @Operation(
        summary = "AI 대화 스트리밍",
        description = "사용자 메시지를 전송하고 AI 응답을 실시간 스트리밍으로 받습니다. SSE(Server-Sent Events) 방식을 사용합니다."
    )
    @GetMapping(value = "/conversations/{conversationId}/stream",
               produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamAIResponse(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "대화 ID", required = true) @PathVariable Long conversationId,
        @Parameter(description = "사용자 메시지", required = true) @RequestParam String message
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
    @Operation(
        summary = "대화 메시지 목록 조회",
        description = "특정 대화 세션의 모든 메시지 내역을 조회합니다."
    )
    @GetMapping("/conversations/{conversationId}/messages")
    public ResponseEntity<Map<String, Object>> getMessages(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "대화 ID", required = true) @PathVariable Long conversationId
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
    @Operation(
        summary = "AI 일정 확정",
        description = "AI가 추천한 일정을 확정하여 실제 여행 일정(Schedule)에 저장합니다."
    )
    @PostMapping("/conversations/{conversationId}/apply-schedule")
    public ResponseEntity<Map<String, Object>> applySchedule(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "대화 ID", required = true) @PathVariable Long conversationId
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
     * POST /api/trip/{tripId}/ai/recommend-schedule
     */
    @Operation(
        summary = "AI 일정 추천 (단일)",
        description = "대화 없이 위시리스트를 기반으로 AI에게 일정을 추천받습니다. 대화 기능이 필요 없을 때 사용하는 단순 추천 API입니다."
    )
    @PostMapping("/recommend-schedule")
    public ResponseEntity<Map<String, Object>> recommendSchedule(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "일정 추천 요청 정보", required = true) @RequestBody AIScheduleRecommendRequest request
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
     * POST /api/trip/{tripId}/ai/recommend-places
     */
    @Operation(
        summary = "AI 장소 추천",
        description = "OpenAI GPT를 사용하여 특정 위치에서 방문할 만한 장소를 추천받습니다. 추천된 장소는 Kakao API를 통해 실제 정보를 조회합니다."
    )
    @PostMapping("/recommend-places")
    public ResponseEntity<List<RecommendedPlaceDto>> recommendPlaces(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "장소 추천 요청 정보", required = true) @RequestBody @Valid PlaceRecommendationRequest request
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

}
