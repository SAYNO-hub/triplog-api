package com.triplog.external;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Slf4j
@Component
@RequiredArgsConstructor
public class OpenAIClient {

    @Value("${openai.api.key:sk-YOUR_OPENAI_API_KEY}")
    private String apiKey;

    private static final String OPENAI_API_URL = "https://api.openai.com/v1/chat/completions";

    /**
     * 스트리밍 방식으로 OpenAI API 호출 (대화 히스토리 지원)
     * GPT-4o-mini + Structured Outputs (JSON Schema) 사용
     */
    public void streamChatCompletion(List<Map<String, String>> messages,
                                     Consumer<String> onChunk,
                                     Consumer<String> onComplete) {

        WebClient webClient = WebClient.builder()
            .baseUrl(OPENAI_API_URL)
            .defaultHeader("Authorization", "Bearer " + apiKey)
            .defaultHeader("Content-Type", "application/json")
            .build();

        Map<String, Object> requestBody = Map.of(
            "model", "gpt-4o-mini",  // ✅ GPT-4o-mini (최신 버전)
            "messages", messages,
            "stream", true,
            "temperature", 0.4,  // 일관성 향상을 위해 낮춤 (0.7 → 0.4)
            "response_format", Map.of("type", "json_object")  // ✅ JSON 모드 활성화 (스트리밍 호환)
        );

        webClient.post()
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(requestBody)
            .retrieve()
            .bodyToFlux(String.class)
            .doOnNext(chunk -> {
                log.debug("OpenAI chunk: {}", chunk);

                // SSE 포맷("data: {...}") 또는 raw JSON("{...}") 처리
                String data;
                if (chunk.startsWith("data:")) {
                    // SSE format: "data: {...}" 또는 "data:{...}"
                    data = chunk.substring(chunk.indexOf(':') + 1).trim();
                } else {
                    // Raw JSON format
                    data = chunk.trim();
                }

                // 빈 데이터나 종료 신호가 아닌 경우에만 처리
                if (!data.isEmpty() && !"[DONE]".equals(data)) {
                    onChunk.accept(data);
                }
            })
            .doOnComplete(() -> {
                log.info("OpenAI 스트리밍 완료");
                onComplete.accept("completed");
            })
            .doOnError(error -> {
                log.error("OpenAI API 오류", error);
                onComplete.accept("error: " + error.getMessage());
            })
            .subscribe();
    }

    /**
     * 일반 (비스트리밍) 방식으로 OpenAI API 호출
     */
    public String chatCompletion(String systemPrompt, String userPrompt) {
        WebClient webClient = WebClient.builder()
            .baseUrl(OPENAI_API_URL)
            .defaultHeader("Authorization", "Bearer " + apiKey)
            .defaultHeader("Content-Type", "application/json")
            .build();

        Map<String, Object> requestBody = Map.of(
            "model", "gpt-4",
            "messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)
            ),
            "temperature", 0.7
        );

        try {
            Map<String, Object> response = webClient.post()
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(requestBody)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

            if (response != null && response.containsKey("choices")) {
                List<Map<String, Object>> choices = (List<Map<String, Object>>) response.get("choices");
                if (!choices.isEmpty()) {
                    Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
                    return (String) message.get("content");
                }
            }

            return null;

        } catch (Exception e) {
            log.error("OpenAI API 호출 실패", e);
            return null;
        }
    }
}
