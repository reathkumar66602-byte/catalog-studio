package com.catalogstudio.supportticket.ai;

import com.catalogstudio.support.config.SupportProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Slf4j
@Component
public class OpenAiEmbeddingClient {

    private final SupportProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public OpenAiEmbeddingClient(SupportProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public boolean available() {
        var ai = properties.support().ai();
        return ai.ragEnabled()
                && "openai".equals(ai.providerKey())
                && StringUtils.hasText(ai.apiKey());
    }

    public float[] embed(String input) {
        List<float[]> batch = embedBatch(List.of(input));
        if (batch.isEmpty()) {
            throw new IllegalStateException("Empty embedding response");
        }
        return batch.getFirst();
    }

    public List<float[]> embedBatch(List<String> inputs) {
        if (inputs == null || inputs.isEmpty()) {
            return List.of();
        }
        String apiKey = properties.support().ai().apiKey();
        if (!StringUtils.hasText(apiKey)) {
            throw new IllegalStateException("OpenAI API key not configured for embeddings");
        }
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("model", properties.support().ai().embeddingModel());
            body.put("input", inputs.size() == 1 ? inputs.getFirst() : inputs);
            int dims = properties.support().ai().embeddingDimensions();
            if (dims > 0 && dims != 1536) {
                body.put("dimensions", dims);
            }

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.openai.com/v1/embeddings"))
                    .timeout(Duration.ofSeconds(Math.max(15, properties.support().ai().timeoutSeconds())))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                log.warn("OpenAI embeddings failed: HTTP {}", response.statusCode());
                throw new IllegalStateException("OpenAI embeddings request failed");
            }
            JsonNode data = objectMapper.readTree(response.body()).path("data");
            List<float[]> vectors = new ArrayList<>(inputs.size());
            for (JsonNode row : data) {
                JsonNode emb = row.path("embedding");
                float[] vector = new float[emb.size()];
                for (int i = 0; i < emb.size(); i++) {
                    vector[i] = (float) emb.get(i).asDouble();
                }
                vectors.add(vector);
            }
            if (vectors.size() != inputs.size()) {
                throw new IllegalStateException("Embedding count mismatch");
            }
            return vectors;
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("OpenAI embeddings error: {}", ex.toString());
            throw new IllegalStateException("OpenAI embeddings request failed", ex);
        }
    }
}
