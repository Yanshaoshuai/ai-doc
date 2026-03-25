package com.example.resumerag.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.rag")
public record AppRagProperties(
        int retrieveTopK,
        int rerankTopK,
        int chunkMaxChars
) {
}
