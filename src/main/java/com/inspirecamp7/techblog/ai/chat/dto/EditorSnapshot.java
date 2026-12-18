package com.inspirecamp7.techblog.ai.chat.dto;

import jakarta.validation.constraints.Size;

/**
 * 글쓰기 화면에 지금 쓰여 있는 제목과 본문. 저장된 글이 아니라 화면에 있는 그대로다.
 * 질문과 칸을 나눠 받아서, 본문이 길어도 질문 길이 제한(1000자)에 걸리지 않는다.
 */
public record EditorSnapshot(
        @Size(max = 255, message = "제목은 {max}자 이하여야 합니다.")
        String title,

        // 답으로 글 전체를 다시 쓰므로 답변 길이(max-tokens)에 맞춰 정했다
        @Size(max = 4000, message = "AI 도우미는 본문 {max}자까지 고칠 수 있습니다.")
        String content
) {
    public EditorSnapshot {
        title = title == null ? "" : title;
        content = content == null ? "" : content;
    }
}
