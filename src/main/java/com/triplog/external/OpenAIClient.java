package com.triplog.external;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;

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
            "model", "gpt-3.5-turbo",  // gpt-4 대신 gpt-3.5-turbo (빠르고 저렴)
            "messages", messages,
            "stream", true,
            "temperature", 0.7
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
     * 스트리밍 방식으로 OpenAI API 호출 - ServerSentEvent 타입 사용
     * (Spring WebFlux 내장 SSE 파서 활용)
     */
    public void streamChatCompletionWithSSE(List<Map<String, String>> messages,
                                            Consumer<String> onChunk,
                                            Consumer<String> onComplete) {

        WebClient webClient = WebClient.builder()
            .baseUrl(OPENAI_API_URL)
            .defaultHeader("Authorization", "Bearer " + apiKey)
            .defaultHeader("Content-Type", "application/json")
            .build();

        Map<String, Object> requestBody = Map.of(
            "model", "gpt-3.5-turbo",
            "messages", messages,
            "stream", true,
            "temperature", 0.7
        );

        webClient.post()
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(requestBody)
            .retrieve()
            .bodyToFlux(new ParameterizedTypeReference<ServerSentEvent<String>>() {})
            .doOnNext(event -> {
                log.debug("SSE Event - id: {}, event: {}, data: {}",
                    event.id(), event.event(), event.data());

                String data = event.data();

                // 빈 데이터나 종료 신호가 아닌 경우에만 처리
                if (data != null && !data.isEmpty() && !"[DONE]".equals(data)) {
                    onChunk.accept(data);
                }
            })
            .doOnComplete(() -> {
                log.info("OpenAI 스트리밍 완료 (SSE)");
                onComplete.accept("completed");
            })
            .doOnError(error -> {
                log.error("OpenAI API 오류 (SSE)", error);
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
