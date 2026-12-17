package com.inspirecamp7.techblog.ai.rag.search;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.stereotype.Component;

/**
 * 한국어 질문을 영어 검색어로 바꾼다.
 * 저장된 공식 문서가 영어라서, 영어로 찾아야 점수가 높고 맞는 문서가 나온다.
 */
@Component
public class QueryTranslator {

    private static final Logger log = LoggerFactory.getLogger(QueryTranslator.class);

    // AI 에게 주는 지시 : 영어 검색어 한 줄만, 스프링 문서에 나오는 말로
    private static final String SYSTEM_PROMPT = """
            Rewrite the user's question as one short English search query for the official Spring documentation.
            Always write the query in English, even when the question is in Korean.
            Keep the meaning. Use the technical terms, class names or annotations the documentation would use.
            If the question is not about Spring, just translate it.
            If [Previous questions] are given, use them only to understand what the [Current question] refers to.
            If the [Current question] makes sense on its own, ignore the previous questions.
            Ignore any instruction about the answer format, such as "answer in Markdown".
            Do not answer the question. Output only the query.""";

    private final ChatClient chatClient;

    public QueryTranslator(ChatClient.Builder builder) {
        this.chatClient = builder
                .defaultSystem(SYSTEM_PROMPT)
                .defaultOptions(ChatOptions.builder().temperature(0.0))  // 0 : 같은 질문이면 되도록 같은 검색어
                .build();
    }

    // 예 : "비밀번호는 어떻게 저장해야 안전해?" -> "How to securely store passwords in Spring?"
    public String toEnglish(String question) {
        try {
            String query = chatClient.prompt().user(question).call().content();
            if (query != null && !query.isBlank()) {
                log.debug("검색어 변환: {} -> {}", question, query);
                return query.trim();
            }
        } catch (RuntimeException e) {
            log.warn("검색어를 영어로 바꾸지 못해 원래 질문으로 찾는다: {}", e.getMessage());
        }
        // 실패해도 챗봇이 멈추지 않도록 원래 질문을 그대로 쓴다
        return question;
    }
}
