package com.inspirecamp7.techblog.ai.chat.dto;

import java.util.List;

public record DocumentSearchResponseData(
        List<SearchItem> results
) {
    public record SearchItem(
            double score,
            String content,
            String source,
            String tech,
            String version
    ) {}
}