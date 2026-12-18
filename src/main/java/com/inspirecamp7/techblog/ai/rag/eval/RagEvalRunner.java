package com.inspirecamp7.techblog.ai.rag.eval;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * --demo=eval 인자가 있을 때만 RAG 품질 평가를 돌린다. (평소 실행에는 비용이 들지 않는다)
 *
 *  --demo=eval                        전과 후를 모두 돌린다 (질문 그대로 / 영어 검색어)
 *  --demo=eval --eval-mode=after      후만 돌린다
 *  --demo=eval --out=경로              리포트 저장 위치 (기본: target/rag-eval-report.md)
 */
@Component
public class RagEvalRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RagEvalRunner.class);
    private static final String DEFAULT_OUT = "target/rag-eval-report.md";

    private final RagEvalService evalService;

    public RagEvalRunner(RagEvalService evalService) {
        this.evalService = evalService;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        List<String> demos = args.getOptionValues("demo");
        if (demos == null || !demos.contains("eval")) {
            return;
        }
        String mode = first(args.getOptionValues("eval-mode"), "both");

        List<RagEvalScorer.Report> reports = new ArrayList<>();
        if (!"after".equals(mode)) {
            reports.add(evalService.run(false));
        }
        if (!"before".equals(mode)) {
            reports.add(evalService.run(true));
        }

        String markdown = "# RAG 품질 평가\n\n"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) + " 실행\n\n"
                + RagEvalScorer.toMarkdown(reports);
        Path out = Path.of(first(args.getOptionValues("out"), DEFAULT_OUT));
        Path parent = out.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(out, markdown, StandardCharsets.UTF_8);
        log.info("RAG 품질 평가 리포트: {}", out.toAbsolutePath());
    }

    private static String first(List<String> values, String fallback) {
        return values == null || values.isEmpty() ? fallback : values.get(0);
    }
}
