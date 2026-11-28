package com.carbontrack.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Calls an OpenAI-compatible {@code /chat/completions} endpoint. Blank settings mean "not configured". */
@Component
public class OpenAiCompatibleLlmClient implements LlmClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();

    public OpenAiCompatibleLlmClient(@Value("${app.llm.base-url:}") String baseUrl,
                                     @Value("${app.llm.api-key:}") String apiKey,
                                     @Value("${app.llm.model:}") String model) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.model = model;
    }

    @Override
    public boolean isConfigured() {
        return !baseUrl.isBlank() && !apiKey.isBlank() && !model.isBlank();
    }

    @Override
    public String ask(String systemPrompt, String context, String question) {
        try {
            String body = mapper.writeValueAsString(Map.of("model", model, "messages", List.of(
                    Map.of("role", "system", "content", systemPrompt),
                    Map.of("role", "user", "content", "Company data:\n" + context + "\n\nQuestion: " + question))));
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl.replaceAll("/+$", "") + "/chat/completions"))
                    .timeout(TIMEOUT).header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey).POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("LLM returned HTTP " + response.statusCode());
            }
            JsonNode text = mapper.readTree(response.body()).at("/choices/0/message/content");
            if (text.isMissingNode() || text.asText().isBlank()) {
                throw new IllegalStateException("LLM returned no answer");
            }
            return text.asText().trim();
        } catch (IOException e) {
            throw new IllegalStateException("LLM call failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("LLM call interrupted", e);
        }
    }
}
