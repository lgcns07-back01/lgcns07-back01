package com.inspirecamp7.techblog.ai.rag.ingest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 공식 문서(.adoc)의 "이 자리에 다른 파일을 넣어라"(include) 줄을 실제 내용으로 바꾼다.
 * 이 줄을 그대로 두면 그 부분의 설명이 벡터 DB 에 저장되지 않는다.
 */
public class AdocIncluder {

    private static final Logger log = LoggerFactory.getLogger(AdocIncluder.class);

    // include::파일주소[옵션] 한 줄. 예제 코드를 넣는 include-code:: 는 해당하지 않는다
    private static final Pattern INCLUDE_LINE = Pattern.compile("(?m)^include::(\\S+?)\\[[^\\]]*\\]$");

    // 공식 문서에서 파일주소 앞에 붙는 표시
    private static final String COMMONS_PAGE = "{commons}@data-commons::page$";  // Spring Data 공통 문서
    private static final String PARTIAL = "partial$";                            // 같은 기술의 조각 문서

    /**
     * @param text     문서 내용
     * @param tech     기술 이름. 예) spring-security
     * @param docsPath 문서 폴더. 예) docs/spring
     */
    public static String fill(String text, String tech, Path docsPath) {
        return INCLUDE_LINE.matcher(text.replace("\r\n", "\n")).replaceAll(match -> {
            Path file = docsPath.resolve(toPath(match.group(1), tech));

            // 받아 두지 않은 파일이면 원래 줄을 그대로 둔다
            if (!Files.isRegularFile(file)) {
                log.warn("끼워 넣을 파일이 없다: {}", file);
                return Matcher.quoteReplacement(match.group());
            }
            // quoteReplacement : 내용에 든 $ 와 \ 를 특별한 기호가 아닌 글자 그대로 넣는다
            return Matcher.quoteReplacement(read(file));
        });
    }

    // 공식 문서의 파일주소를 우리 폴더의 경로로 바꾼다
    private static String toPath(String target, String tech) {
        if (target.startsWith(COMMONS_PAGE)) {
            return "spring-data-commons/" + target.substring(COMMONS_PAGE.length());
        }
        if (target.startsWith(PARTIAL)) {
            return tech + "/partials/" + target.substring(PARTIAL.length());
        }
        return tech + "/" + target;
    }

    private static String read(Path file) {
        try {
            return Files.readString(file).replace("\r\n", "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
