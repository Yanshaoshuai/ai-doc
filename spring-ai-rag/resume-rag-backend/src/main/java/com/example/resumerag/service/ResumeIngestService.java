package com.example.resumerag.service;

import com.example.resumerag.config.AppRagProperties;
import com.example.resumerag.rag.MarkdownChunker;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ResumeIngestService {

    private final VectorStore vectorStore;
    private final AppRagProperties ragProperties;

    public ResumeIngestService(VectorStore vectorStore, AppRagProperties ragProperties) {
        this.vectorStore = vectorStore;
        this.ragProperties = ragProperties;
    }

    public int ingest(String resumeName, String candidateName, String candidatePhone, String markdown) {
        FilterExpressionBuilder filter = new FilterExpressionBuilder();
        vectorStore.delete(filter.eq("resumeName", resumeName).build());

        List<String> chunks = MarkdownChunker.chunk(markdown, ragProperties.chunkMaxChars());
        List<Document> documents = new ArrayList<>();
        int index = 0;
        for (String chunk : chunks) {
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("resumeName", resumeName);
            metadata.put("candidateName", candidateName);
            metadata.put("candidatePhone", candidatePhone);
            metadata.put("chunkIndex", index++);
            documents.add(new Document(chunk, metadata));
        }
        if (!documents.isEmpty()) {
            vectorStore.add(documents);
        }
        return documents.size();
    }
}
