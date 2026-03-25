package com.example.resumerag.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Calls Ollama {@code /api/embed} with the reranker model. Qwen3-style rerankers
 * are exposed as embedding models on Ollama; we score each query–passage pair
 * from the returned vector (L2 norm as a relevance proxy).
 */
@Component
public class OllamaRerankerClient {

    private final RestClient restClient;
    private final String rerankerModel;
    private final ObjectMapper objectMapper;
    private final int embedBatchSize;

    public OllamaRerankerClient(
            @Value("${spring.ai.ollama.base-url}") String ollamaBaseUrl,
            @Value("${app.ollama.reranker-model}") String rerankerModel,
            @Value("${app.ollama.rerank-embed-batch-size:4}") int embedBatchSize,
            ObjectMapper objectMapper
    ) {
        this.restClient = RestClient.builder()
                .baseUrl(ollamaBaseUrl.replaceAll("/$", ""))
                .build();
        this.rerankerModel = rerankerModel;
        this.embedBatchSize = Math.max(1, embedBatchSize);
        this.objectMapper = objectMapper;
    }

    /**
     * @return scores aligned with {@code passages} (higher = more relevant), or {@code null} if Ollama failed (caller should fall back to vector order).
     */
    public List<Double> scorePairs(String query, List<String> passages) {
        if (passages.isEmpty()) {
            return List.of();
        }
        List<String> inputs = new ArrayList<>(passages.size());
        for (String passage : passages) {
            inputs.add(formatPair(query, passage));
        }
        try {
            List<Double> scores = new ArrayList<>(passages.size());
            for (int from = 0; from < inputs.size(); from += embedBatchSize) {
                int to = Math.min(from + embedBatchSize, inputs.size());
                List<String> batch = inputs.subList(from, to);
                scores.addAll(embedBatch(batch));
            }
            return scores;
        } catch (Exception e) {
            return null;
        }
    }

    private List<Double> embedBatch(List<String> batchInputs) throws java.io.IOException {
        Map<String, Object> payload = new HashMap<>();
        payload.put("model", rerankerModel);
        payload.put("input", batchInputs);

        String body = restClient.post()
                .uri("/api/embed")
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(String.class);

        if (body == null) {
            throw new IllegalStateException("empty embed response");
        }
        JsonNode root = objectMapper.readTree(body);
        JsonNode embeddings = root.get("embeddings");
        if (embeddings == null || !embeddings.isArray()) {
            throw new IllegalStateException("no embeddings in response");
        }
        List<Double> scores = new ArrayList<>();
        for (JsonNode emb : embeddings) {
            scores.add(scoreFromEmbedding(emb));
        }
        return scores;
    }

    private static String formatPair(String query, String passage) {
        return "<Instruct>: Given a web search query, retrieve relevant passages that answer the query\n"
                + "<Query>: " + query + "\n"
                + "<Document>: " + passage;
    }

    private static double scoreFromEmbedding(JsonNode emb) {
        if (emb == null || !emb.isArray() || emb.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        for (JsonNode n : emb) {
            double v = n.asDouble();
            sum += v * v;
        }
        return Math.sqrt(sum);
    }
}
