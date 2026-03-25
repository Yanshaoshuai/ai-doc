package com.example.resumerag.service;

import com.example.resumerag.config.AppRagProperties;
import com.example.resumerag.rag.OllamaRerankerClient;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
public class RagQueryService {

    private final VectorStore vectorStore;
    private final OllamaRerankerClient rerankerClient;
    private final ChatClient chatClient;
    private final AppRagProperties ragProperties;

    public RagQueryService(
            VectorStore vectorStore,
            OllamaRerankerClient rerankerClient,
            ChatModel chatModel,
            AppRagProperties ragProperties
    ) {
        this.vectorStore = vectorStore;
        this.rerankerClient = rerankerClient;
        this.chatClient = ChatClient.create(chatModel);
        this.ragProperties = ragProperties;
    }

    public String answer(String question, String candidatePhone) {
        FilterExpressionBuilder filter = new FilterExpressionBuilder();
        SearchRequest request = SearchRequest.builder()
                .query(question)
                .topK(ragProperties.retrieveTopK())
                .filterExpression(filter.eq("candidatePhone", candidatePhone).build())
                .build();

        List<Document> retrieved = vectorStore.similaritySearch(request);
        assert retrieved != null;
        if (retrieved.isEmpty()) {
            return "未找到手机号为「" + candidatePhone + "」的简历索引，请先上传对应的 Markdown 简历。";
        }

        List<String> passages = retrieved.stream().map(Document::getText).toList();
        List<Double> rerankScores = rerankerClient.scorePairs(question, passages);

        List<Integer> order;
        if (rerankScores == null || rerankScores.size() != passages.size()) {
            order = IntStream.range(0, retrieved.size()).boxed().toList();
        } else {
            order = IntStream.range(0, retrieved.size()).boxed()
                    .sorted(Comparator.comparingDouble(rerankScores::get).reversed())
                    .toList();
        }

        int take = Math.min(ragProperties.rerankTopK(), order.size());
        List<Document> top = new ArrayList<>();
        for (int k = 0; k < take; k++) {
            top.add(retrieved.get(order.get(k)));
        }

        String context = top.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n\n---\n\n"));

        Document first = top.get(0);
        Object name = first.getMetadata().getOrDefault("candidateName", "");
        Object phone = first.getMetadata().getOrDefault("candidatePhone", "");
        Object resumeNameMeta = first.getMetadata().getOrDefault("resumeName", "");

        String system = "你是招聘与简历分析助手。请仅根据「简历片段」回答用户问题；若片段中没有相关信息，请直接说明无法从简历中得出该结论，不要编造。";
        String user = "简历名（元数据）: " + resumeNameMeta + "\n"
                + "候选人姓名: " + name + "\n"
                + "候选人手机: " + phone + "\n\n"
                + "简历片段：\n" + context + "\n\n"
                + "问题：\n" + question;

        return chatClient.prompt()
                .system(system)
                .user(user)
                .call()
                .content();
    }
}
