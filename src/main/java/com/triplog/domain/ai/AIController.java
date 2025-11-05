package com.triplog.domain.ai;

import com.triplog.dto.WishlistDto;
import com.triplog.domain.wishlist.WishlistService;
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

@Slf4j
@RestController
@RequestMapping("/api/v1/trips/{tripId}/ai")
@RequiredArgsConstructor
public class AIController {

    private final AIService aiService;
    private final WishlistService wishlistService;

    /**
     * AI 대화 시작
     * POST /api/v1/trips/{tripId}/ai/conversations
     */
    @PostMapping("/conversations")
    public ResponseEntity<Map<String, Object>> startConversation(
        @PathVariable Long tripId,
        @RequestBody(required = false) Map<String, Object> request
    ) {
        log.info("AI 대화 시작: tripId={}", tripId);

        // 선택된 위시리스트 ID 추출
        List<Long> selectedWishlistIds = request != null ?
            (List<Long>) request.get("selectedWishlistIds") : null;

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
     * GET /api/v1/trips/{tripId}/ai/conversations/{conversationId}/stream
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
     * GET /api/v1/trips/{tripId}/ai/conversations/{conversationId}/messages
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

    // TODO: AI 일정 적용 기능 (다음 주 구현 예정)
    // POST /api/v1/trips/{tripId}/ai/conversations/{conversationId}/apply
    /*
    @PostMapping("/conversations/{conversationId}/apply")
    public ResponseEntity<Map<String, Object>> applySchedule(
        @PathVariable Long tripId,
        @PathVariable Long conversationId
    ) {
        log.info("AI 일정 적용: conversationId={}", conversationId);

        aiService.applySchedule(conversationId);

        Map<String, Object> response = new HashMap<>();
        response.put("message", "일정이 적용되었습니다");
        response.put("conversationId", conversationId);
        return ResponseEntity.ok(response);
    }
    */

    /**
     * 위시리스트 그룹핑 조회
     * GET /api/v1/trips/{tripId}/ai/wishlists/grouped
     */
    @GetMapping("/wishlists/grouped")
    public ResponseEntity<Map<String, List<WishlistDto>>> getWishlistsGrouped(
        @PathVariable Long tripId,
        @RequestParam(defaultValue = "country") String groupBy
    ) {
        log.info("위시리스트 그룹핑 조회: tripId={}, groupBy={}", tripId, groupBy);

        Map<String, List<WishlistDto>> grouped = wishlistService.getWishlistsGrouped(tripId, groupBy);

        return ResponseEntity.ok(grouped);
    }
}
