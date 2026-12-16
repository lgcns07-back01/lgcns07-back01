package com.inspirecamp7.techblog.ai.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(
        @NotBlank(message = "질문을 1~1000자로 입력해 주세요.")
        @Size(max = 1000, message = "질문을 1~1000자로 입력해 주세요.")
        String question,

        @Size(max = 64, message = "conversationId는 64자 이하로 입력해 주세요.")
        String conversationId
) {}