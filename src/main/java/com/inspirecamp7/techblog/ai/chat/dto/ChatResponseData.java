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

    // TODO 미리보기에서 저장할 때 사용할 requestId와 수정안의 서버 기록값인 basePostUpdatedAt을 전달한다.
    public record DraftPostDto(
            Long postId,
            String title,
            String content
    ) {}
}