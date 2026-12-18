package com.inspirecamp7.techblog.ai.rag.search;

import java.util.regex.Pattern;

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
            This query is for a vector search over documentation, not a web search engine.
            Do not add search operators such as site: or quotes, and do not add URLs.
            Do not answer the question. Output only the query.""";

    // AI 가 검색어 끝에 "Spring documentation"처럼 어느 문서에나 맞는 말을 붙이면
    // 상관없는 문서까지 점수가 기준(0.4)을 넘어서, 문서에 없는 질문에도 문서가 딸려 온다. 이런 말은 지운다
    // documentation 은 앞의 꾸밈말(in the official Spring)까지 지운다
    private static final Pattern DOCUMENTATION = Pattern.compile(
            "(?i)(?<![\\w/-])(in\\s+)?(the\\s+)?((official|spring|reference)\\s+)*documentation(?![\\w/-])");
    // docs, guide 는 기술 이름(Spring REST Docs)이나 주소(/v3/api-docs)에도 나와서, official · Spring · reference 바로 뒤일 때만 지운다
    private static final Pattern QUALIFIED_DOCS = Pattern.compile(
            "(?i)(?<![\\w/-])(in\\s+)?(the\\s+)?(official|spring|reference)(\\s+(official|spring|reference))*\\s+(docs|guide)(?![\\w/-])");

    // AI 가 웹 검색 습관으로 "site:spring.io/docs" 나 주소를 붙일 때가 있다.
    // 우리 검색은 뜻을 비교하는 벡터 검색이라 이 말도 "스프링 문서"로 읽혀서 모든 문서의 점수를 올린다. 통째로 지운다
    private static final Pattern SITE_OR_URL = Pattern.compile("(?i)(?<!\\S)(site:\\S+|https?://\\S+)");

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
                String cleaned = withoutGenericWords(query);
                log.debug("검색어 변환: {} -> {}", question, cleaned);
                return cleaned;
            }
        } catch (RuntimeException e) {
            log.warn("검색어를 영어로 바꾸지 못해 원래 질문으로 찾는다: {}", e.getMessage());
        }
        // 실패해도 챗봇이 멈추지 않도록 원래 질문을 그대로 쓴다
        return question;
    }

    // 예 : "Kafka consumer creation Spring documentation" -> "Kafka consumer creation"
    // 예 : "Kafka consumer creation site:spring.io/docs" -> "Kafka consumer creation"
    static String withoutGenericWords(String query) {
        String cleaned = SITE_OR_URL.matcher(query).replaceAll(" ");
        cleaned = DOCUMENTATION.matcher(cleaned).replaceAll(" ");
        cleaned = QUALIFIED_DOCS.matcher(cleaned).replaceAll(" ")
                .replaceAll("\\s+", " ")
                .trim();
        // 지우고 나서 남은 게 없으면 원래 검색어를 쓴다
        return cleaned.isEmpty() ? query.trim() : cleaned;
    }
}
