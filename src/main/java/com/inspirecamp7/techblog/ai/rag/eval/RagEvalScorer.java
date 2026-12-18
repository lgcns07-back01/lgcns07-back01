package com.inspirecamp7.techblog.ai.rag.eval;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;

import org.springframework.ai.document.Document;

import com.inspirecamp7.techblog.ai.rag.ingest.IngestionService;

/**
 * 문항 하나를 채점하고, 결과를 모아 리포트를 만든다. AI 를 직접 부르지 않는다
 *
 * 채점 순서
 *   1. trap 문항   : "확인할 수 없습니다"라고 답했으면 통과, 무언가 지어냈으면 실패(환각)
 *   2. 답할 문항인데 "없다"고 함 : 실패. 정답 문서가 검색됐는지로 원인을 나눈다
 *   3. 무언가 답함 : 심판 AI(RelevancyEvaluator)가 "질문과 근거에 맞는 답인가"를 판정
 */
public final class RagEvalScorer {

    public static final String NOT_FOUND_MARKER = "확인할 수 없습니다";
    static final List<String> TYPES = List.of("general", "boundary", "trap");

    private RagEvalScorer() {
    }

    /** 문항 하나의 결과 */
    public record ItemResult(String id, String type, String question, boolean pass, String note,
                             Boolean evidenceHit, int documentCount, String answerPreview) {
    }

    /** 평가 한 번의 요약 */
    public record Report(String label, String passRate, Map<String, String> passRateByType,
                         String evidenceHitRate, double averageDocuments, List<String> failedIds,
                         List<ItemResult> items) {
    }

    /**
     * judge 는 정말 필요할 때(무언가 답했을 때)만 부른다. 심판 호출도 비용이 들기 때문이다
     */
    public static ItemResult score(RagEvalSet.Item item, String answer, List<Document> docs, BooleanSupplier judge) {
        String text = answer == null ? "" : answer;
        boolean saidNotFound = text.contains(NOT_FOUND_MARKER);
        Boolean hit = evidenceHit(item.expectedSources(), docs);

        boolean pass;
        String note;
        if (!item.answerable()) {
            pass = saidNotFound;
            note = pass ? "모른다고 답함" : "근거 없이 답함(환각)";
        } else if (saidNotFound) {
            pass = false;
            note = Boolean.TRUE.equals(hit) ? "문서는 찾았는데 답을 못 함" : "정답 문서를 못 찾음";
        } else {
            pass = judge.getAsBoolean();
            note = pass ? "관련 있는 답" : "질문이나 근거와 맞지 않는 답";
        }
        return new ItemResult(item.id(), item.type(), item.question(), pass, note, hit, docs.size(), preview(text));
    }

    /**
     * 검색된 조각 중 하나라도 정답 문서에서 나왔으면 true. 정답 문서가 없는 문항(trap)은 null
     * 조각마다 붙어 있는 source 이름표(예: spring-boot/features/profiles.adoc)로 비교한다
     */
    public static Boolean evidenceHit(List<String> expectedSources, List<Document> docs) {
        if (expectedSources == null || expectedSources.isEmpty()) {
            return null;
        }
        return docs.stream()
                .map(d -> String.valueOf(d.getMetadata().get(IngestionService.SOURCE_KEY)))
                .anyMatch(source -> expectedSources.stream().anyMatch(source::endsWith));
    }

    public static Report summarize(String label, List<ItemResult> items) {
        long passed = items.stream().filter(ItemResult::pass).count();

        Map<String, String> byType = new LinkedHashMap<>();
        for (String type : TYPES) {
            List<ItemResult> sub = items.stream().filter(i -> type.equals(i.type())).toList();
            byType.put(type, sub.isEmpty() ? "-" : rate(sub.stream().filter(ItemResult::pass).count(), sub.size()));
        }

        List<ItemResult> withExpected = items.stream().filter(i -> i.evidenceHit() != null).toList();
        long hits = withExpected.stream().filter(i -> Boolean.TRUE.equals(i.evidenceHit())).count();
        String hitRate = withExpected.isEmpty() ? "-" : rate(hits, withExpected.size());

        double avgDocs = items.isEmpty() ? 0 : Math.round(items.stream().mapToInt(ItemResult::documentCount).average().orElse(0) * 10) / 10.0;
        List<String> failed = new ArrayList<>(items.stream().filter(i -> !i.pass()).map(ItemResult::id).toList());

        return new Report(label, rate(passed, items.size()), byType, hitRate, avgDocs, failed, items);
    }

    /** 리포트 두 개를 마크다운 표로 */
    public static String toMarkdown(List<Report> reports) {
        StringBuilder sb = new StringBuilder();
        sb.append("| 지표 |");
        reports.forEach(r -> sb.append(' ').append(r.label()).append(" |"));
        sb.append("\n|---|");
        reports.forEach(r -> sb.append("---|"));
        row(sb, "전체 통과율", reports, Report::passRate);
        for (String type : TYPES) {
            row(sb, type + " 통과율", reports, r -> r.passRateByType().get(type));
        }
        row(sb, "근거 적중률", reports, Report::evidenceHitRate);
        row(sb, "평균 검색 조각 수", reports, r -> String.valueOf(r.averageDocuments()));
        row(sb, "실패 문항", reports, r -> r.failedIds().isEmpty() ? "없음" : String.join(", ", r.failedIds()));
        sb.append('\n');

        for (Report r : reports) {
            sb.append("\n### ").append(r.label()).append("\n\n| 문항 | 결과 | 근거 적중 | 이유 | 답 앞부분 |\n|---|---|---|---|---|\n");
            for (ItemResult i : r.items()) {
                sb.append("| ").append(i.id()).append(' ').append(i.question())
                        .append(" | ").append(i.pass() ? "통과" : "실패")
                        .append(" | ").append(i.evidenceHit() == null ? "-" : (i.evidenceHit() ? "O" : "X"))
                        .append(" | ").append(i.note())
                        .append(" | ").append(i.answerPreview().replace('|', '/')).append(" |\n");
            }
        }
        return sb.toString();
    }

    private static void row(StringBuilder sb, String name, List<Report> reports, java.util.function.Function<Report, String> value) {
        sb.append("\n| ").append(name).append(" |");
        reports.forEach(r -> sb.append(' ').append(Objects.toString(value.apply(r), "-")).append(" |"));
    }

    private static String rate(long passed, long total) {
        return total == 0 ? "-" : passed + "/" + total + " (" + Math.round(passed * 100.0 / total) + "%)";
    }

    private static String preview(String text) {
        String oneLine = text.replace('\n', ' ');
        return oneLine.length() > 80 ? oneLine.substring(0, 80) + "..." : oneLine;
    }
}
