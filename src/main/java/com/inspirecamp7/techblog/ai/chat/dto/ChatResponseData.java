package com.inspirecamp7.techblog.ai.chat.dto;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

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

    // postId, title, content 말고는 서버가 붙이는 저장용 값이다. 화면은 받은 그대로 돌려보낸다
    // 새 글이면 requestId 만 있고 postId, basePostUpdatedAt, postVersion, categoryId, expiresAt 은 null
    public record DraftPostDto(
            Long postId,
            String title,
            String content,
            UUID requestId,
            LocalDateTime basePostUpdatedAt,
            Long postVersion,
            Long categoryId,
            Instant expiresAt
    ) {}
}