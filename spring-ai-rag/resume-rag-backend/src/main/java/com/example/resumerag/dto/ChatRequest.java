package com.example.resumerag.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;

public record ChatRequest(
        @NotBlank(message = "问题不能为空")
        String question,
        @NotBlank(message = "候选人手机号不能为空")
        @JsonAlias({ "resumeName" })
        String candidatePhone
) {
}
