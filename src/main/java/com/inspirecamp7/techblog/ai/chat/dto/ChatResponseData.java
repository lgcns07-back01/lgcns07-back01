package com.inspirecamp7.techblog.ai.chat.dto;

import java.util.List;

public record ChatResponseData(
        String answer,
        List<DocumentSourceDto> sources,
        DraftPostDto draft
) {
    public record DocumentSourceDto(
            String source,
            String tech,
            String version
    ) {}

    public record DraftPostDto(
            Long postId,
            String title,
            String content
    ) {}
}