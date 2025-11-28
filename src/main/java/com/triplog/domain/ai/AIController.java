package com.triplog.domain.ai;

import com.triplog.dto.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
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
    @Operation(
        summary = "AI 대화 시작",
        description = """
            AI 플래너와의 대화형 일정 계획을 시작합니다.

            - 선택된 위시리스트 항목들을 기반으로 AI가 초기 질문을 생성합니다
            - 대화 세션이 생성되며 conversationId가 반환됩니다
            - AI의 초기 메시지(인사말 및 첫 질문)가 함께 반환됩니다
            - 이후 /stream 엔드포인트를 통해 실시간 대화가 가능합니다
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "201",
            description = "대화가 성공적으로 시작됨",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        {
                          "conversationId": 123,
                          "status": "ACTIVE",
                          "initialMessage": {
                            "role": "ASSISTANT",
                            "content": "안녕하세요! 선택하신 위시리스트를 바탕으로 멋진 여행 일정을 만들어드릴게요. 어떤 스타일의 여행을 원하시나요?"
                          }
                        }
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "400", description = "잘못된 요청"),
        @ApiResponse(responseCode = "404", description = "여행을 찾을 수 없음")
    })
    @PostMapping("/conversations")
    public ResponseEntity<Map<String, Object>> startConversation(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "선택된 위시리스트 ID 목록") @RequestBody(required = false) AIConversationStartRequest request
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
    @Operation(
        summary = "AI 대화 스트리밍 (SSE)",
        description = """
            사용자 메시지를 전송하고 AI 응답을 Server-Sent Events(SSE)로 실시간 스트리밍합니다.

            **이벤트 타입:**
            - `CHAT`: AI의 텍스트 응답 (토큰 단위로 실시간 스트리밍)
              - data: {"text": "새로운 텍스트", "index": 누적 길이}
            - `MARKER`: 장소 마커 정보 (지도 표시 + 일정 정보, 각 장소별)
              - data: {"wishlistId", "name", "lat", "lng", "order", "arrivalTime", "durationMinutes", "description"}
              - **주요 이벤트: 일정 데이터는 MARKER 이벤트로 전달됨**
            - `DONE`: 응답 완료 신호
              - data: {"message": "응답 완료", "messageId": AI 메시지 ID, "hasScheduleItems": true/false, "scheduleItems": [...]}
              - scheduleItems는 호환성을 위해 포함됨 (MARKER 이벤트 사용 권장)

            **사용 예시:**
            1. EventSource로 연결: GET /stream?message=친구와 힐링 여행 추천해줘
            2. CHAT 이벤트로 AI 응답 텍스트를 실시간으로 받음
            3. MARKER 이벤트로 추천 장소의 위치와 일정 정보를 받아 지도에 표시
            4. DONE 이벤트로 응답 완료 확인 (또는 scheduleItems 배열 일괄 처리)

            **타임아웃:** 60초 (응답이 없으면 자동 종료)
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "스트리밍 시작됨 (Content-Type: text/event-stream)",
            content = @Content(
                mediaType = "text/event-stream",
                examples = @ExampleObject(
                    value = """
                        event: CHAT
                        data: {"text":"좋은 ","index":4}

                        event: CHAT
                        data: {"text":"여행지를 ","index":10}

                        event: MARKER
                        data: {"wishlistId":123,"name":"성산일출봉","lat":33.4583,"lng":126.9425,"order":1,"arrivalTime":"09:00","durationMinutes":120,"description":"일출 명소"}

                        event: MARKER
                        data: {"wishlistId":124,"name":"우도","lat":33.5011,"lng":126.9542,"order":2,"arrivalTime":"12:00","durationMinutes":180,"description":"섬 여행"}

                        event: DONE
                        data: {"message":"응답 완료","messageId":456,"hasScheduleItems":true,"scheduleItems":[...]}
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "404", description = "대화를 찾을 수 없음"),
        @ApiResponse(responseCode = "408", description = "타임아웃 (60초)")
    })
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

                // SSE 표준 포맷으로 전송: MediaType 명시로 JSON 직렬화 보장
                emitter.send(SseEmitter.event()
                    .name(eventType)
                    .data(eventData, MediaType.APPLICATION_JSON));

                // 완료 또는 에러 시 emitter 종료
                if ("DONE".equals(eventType) || "error".equals(eventType)) {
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
    @Operation(
        summary = "대화 히스토리 조회",
        description = """
            특정 대화 세션의 전체 메시지 기록을 조회합니다.

            - 사용자와 AI의 모든 대화 내용이 시간순으로 반환됩니다
            - 대화 재개 시 이전 컨텍스트를 확인할 때 사용합니다
            - role: USER (사용자 메시지), ASSISTANT (AI 응답)
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "메시지 목록 조회 성공",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        {
                          "messages": [
                            {
                              "id": 1,
                              "role": "ASSISTANT",
                              "content": "안녕하세요! 어떤 여행을 원하시나요?",
                              "createdAt": "2025-11-18T10:00:00"
                            },
                            {
                              "id": 2,
                              "role": "USER",
                              "content": "친구와 힐링 여행 추천해줘",
                              "createdAt": "2025-11-18T10:01:00"
                            }
                          ]
                        }
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "404", description = "대화를 찾을 수 없음")
    })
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
     * POST /api/trips/{tripId}/ai/conversations/{conversationId}/apply-schedules
     */
    @Operation(
        summary = "AI 추천 일정 확정",
        description = """
            AI가 대화를 통해 추천한 일정을 실제 여행 스케줄로 확정합니다.

            **두 가지 방식 지원:**

            **방식 1: wishlistIds 직접 전달 (기존 방식)**
            - 프론트엔드에서 AI가 추천한 순서대로 wishlistId 배열을 전달
            - 배열 순서대로 visitOrder가 1부터 자동 설정됨
            - 예시:
            ```json
            {
              "travelDate": "2025-11-25",
              "wishlistIds": [8, 9, 10, 11]
            }
            ```

            **방식 2: aiMessageId 전달 (신규, 권장)**
            - AI 응답 메시지의 ID만 전달하면 서버가 자동으로 일정 추출
            - SSE stream의 DONE 이벤트에서 받은 messageId 사용
            - 더 간단하고 안전함 (순서 보장, 에러 방지)
            - 예시:
            ```json
            {
              "travelDate": "2025-11-25",
              "aiMessageId": 139
            }
            ```

            **공통 사항:**
            - wishlistId에서 placeId를 조회하여 Schedule이 생성됩니다
            - 확정 후에는 일반 일정 API로 수정/삭제가 가능합니다
            - wishlistIds와 aiMessageId 중 하나는 필수입니다 (둘 다 사용 불가)
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "201",
            description = "일정이 성공적으로 확정됨",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        {
                          "conversationId": 123,
                          "message": "일정이 확정되었습니다",
                          "scheduleCount": 4
                        }
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "404", description = "대화를 찾을 수 없음"),
        @ApiResponse(responseCode = "400", description = "잘못된 요청 (wishlistIds 누락 등)")
    })
    @PostMapping("/conversations/{conversationId}/apply-schedules")
    public ResponseEntity<Map<String, Object>> applySchedule(
        @Parameter(description = "여행 ID", required = true) @PathVariable Long tripId,
        @Parameter(description = "대화 ID", required = true) @PathVariable Long conversationId,
        @Parameter(description = "일정 확정 요청 정보", required = true) @Valid @RequestBody AIApplySchedulesRequest request
    ) {
        log.info("AI 일정 확정: tripId={}, conversationId={}, travelDate={}, wishlistIds={}, aiMessageId={}",
            tripId, conversationId, request.getTravelDate(), request.getWishlistIds(), request.getAiMessageId());

        // aiMessageId 또는 wishlistIds 중 하나는 필수
        if ((request.getWishlistIds() == null || request.getWishlistIds().isEmpty()) && request.getAiMessageId() == null) {
            throw new IllegalArgumentException("wishlistIds 또는 aiMessageId 중 하나는 필수입니다");
        }

        String conversationStatus = aiService.applySchedule(conversationId, request.getTravelDate(), request.getWishlistIds(), request.getAiMessageId());

        Map<String, Object> response = new HashMap<>();
        response.put("conversationId", conversationId);
        response.put("conversationStatus", conversationStatus);  // ✅ 대화 상태 반환 (COMPLETED)
        response.put("message", "일정이 확정되었습니다");

        // scheduleCount는 wishlistIds가 있을 때만 표시 (aiMessageId 사용 시에는 알 수 없음)
        if (request.getWishlistIds() != null && !request.getWishlistIds().isEmpty()) {
            response.put("scheduleCount", request.getWishlistIds().size());
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * AI 일정 추천 요청 (raw)
     * POST /api/trips/{tripId}/ai/recommend-schedules
     */
    @Operation(
        summary = "AI 일정 추천 (비대화형)",
        description = """
            위시리스트와 사용자 프롬프트를 기반으로 AI가 즉시 여행 일정을 추천합니다.

            **대화형 API와의 차이점:**
            - 대화 없이 즉시 일정 추천을 받습니다
            - 원본 텍스트(rawText)와 구조화된 JSON(rawJson)을 함께 반환합니다
            - 필요시 나중에 Schedule로 변환하여 저장할 수 있습니다

            **요청 예시:**
            - wishlistIds: 위시리스트에 담긴 장소 ID 목록
            - prompt: "친구와 함께 힐링하는 여행 일정 추천해줘"
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "일정 추천 성공",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        {
                          "itineraryRawId": 777,
                          "rawText": "1일차: 오전 9시 - 성산일출봉 방문 (2시간)\\n오전 11시 - 섭지코지 산책 (1시간)...",
                          "rawJson": {
                            "day1": [
                              {"time": "09:00", "place": "성산일출봉", "duration": 120},
                              {"time": "11:00", "place": "섭지코지", "duration": 60}
                            ]
                          },
                          "used": false
                        }
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "400", description = "잘못된 요청"),
        @ApiResponse(responseCode = "404", description = "여행을 찾을 수 없음")
    })
    @PostMapping("/recommend-schedules")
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
     * POST /api/trips/{tripId}/ai/recommend-places
     */
    @Operation(
        summary = "AI 장소 추천 (지도용)",
        description = """
            특정 위치나 조건을 기반으로 AI가 방문할 장소를 추천합니다.

            **사용 시나리오:**
            - 지도에서 특정 지역 클릭 시 주변 추천 장소 표시
            - "제주공항 근처 아침식사 가능한 곳" 같은 자연어 질의
            - 추천된 장소를 위시리스트에 바로 추가 가능

            **요청 파라미터:**
            - location: 위치 정보 또는 지역명
            - count: 추천받을 장소 개수 (기본값: 5)

            **응답:**
            - 장소 ID, 이름, 주소, 좌표 등 장소 정보 배열
            """
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "장소 추천 성공",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                        [
                          {
                            "placeId": 102,
                            "name": "올레국수",
                            "category": "음식점 > 한식",
                            "address": "제주시 애월읍 고내로 123",
                            "lat": 33.4996,
                            "lng": 126.4819,
                            "imageUrl": "https://example.com/image.jpg",
                            "rating": 4.5
                          },
                          {
                            "placeId": 103,
                            "name": "제주공항 조식 카페",
                            "category": "카페",
                            "address": "제주시 공항로 456",
                            "lat": 33.5066,
                            "lng": 126.4926,
                            "imageUrl": null,
                            "rating": 4.2
                          }
                        ]
                        """
                )
            )
        ),
        @ApiResponse(responseCode = "400", description = "잘못된 요청 (location 누락 등)"),
        @ApiResponse(responseCode = "404", description = "여행을 찾을 수 없음")
    })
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
}
