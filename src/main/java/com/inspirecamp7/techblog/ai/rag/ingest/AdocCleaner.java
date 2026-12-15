package com.inspirecamp7.techblog.ai.rag.ingest;

/**
 * 공식 문서(.adoc)에서 우리가 쓰지 않는 부분을 덜어낸다.
 * 남기는 것 : 설명 글, 자바 예제
 */
public class AdocCleaner {

    // [source,kotlin ...] 또는 [source,xml ...] 로 시작하는 예제 상자 하나
    private static final String KOTLIN_XML_BLOCK = "(?s)\\[source,(kotlin|xml)[^\\]]*\\]\\n----\\n.*?\\n----";

    // 예제 상자 위에 붙은 제목 (Kotlin::  Xml::)
    private static final String KOTLIN_XML_TITLE = "(?m)^(Kotlin|Xml|XML)::\\n\\+\\n";

    // 날짜로 시작하는 줄 = 로그
    private static final String LOG_LINE = "(?m)^\\d{4}-\\d{2}-\\d{2}T.*\\n";

    // 빈 줄이 3개 넘게 이어진 곳
    private static final String MANY_BLANK_LINES = "\\n{3,}";

    public static String clean(String text) {
        return text.replace("\r\n", "\n")
                .replaceAll(KOTLIN_XML_BLOCK, "")
                .replaceAll(KOTLIN_XML_TITLE, "")
                .replaceAll(LOG_LINE, "")
                .replaceAll(MANY_BLANK_LINES, "\n\n");
    }
}
