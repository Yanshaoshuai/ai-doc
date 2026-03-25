package com.example.resumerag.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", "请求参数校验失败");
        body.put("detail", detail.isEmpty() ? ex.getMessage() : detail);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> handleUnreadable(HttpMessageNotReadableException ex) {
        String msg = ex.getMostSpecificCause() != null
                ? ex.getMostSpecificCause().getMessage()
                : ex.getMessage();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
                "error", "无法解析 JSON 请求体",
                "detail", msg != null ? msg : "请确认 Content-Type 为 application/json，且包含 question 与 candidatePhone 字段"
        ));
    }

    @ExceptionHandler(RestClientException.class)
    public ResponseEntity<Map<String, String>> handleOllamaOrHttp(RestClientException ex) {
        String msg = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
        boolean likelyOllama = msg.contains("ollama") || msg.contains("model failed")
                || msg.contains("11434") || msg.contains("load");
        String hint = likelyOllama
                ? "上游 Ollama 调用失败（常见：显存/内存不足、模型未 pull、多模型同时加载失败）。请在该机执行 ollama logs 查看详情，或减小并发、换更小模型、设置 OLLAMA_MAX_LOADED_MODELS 等。"
                : "调用外部 HTTP 服务失败。";
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "error", msg,
                "hint", hint
        ));
    }
}
