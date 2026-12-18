package com.inspirecamp7.techblog.ai.rag.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import com.inspirecamp7.techblog.ai.rag.eval.RagEvalScorer.ItemResult;
import com.inspirecamp7.techblog.ai.rag.eval.RagEvalScorer.Report;
import com.inspirecamp7.techblog.ai.rag.ingest.IngestionService;

import tools.jackson.databind.json.JsonMapper;

// 채점 규칙과 평가 문항만 확인한다. OpenAI 와 DB 는 쓰지 않는다
class RagEvalScorerTest {

    private static final String PASSWORD = "spring-security/features/authentication/password-storage.adoc";
    private static final String NOT_FOUND = "제공된 문서에서 확인할 수 없습니다.";

    private final RagEvalSet.Item answerable = new RagEvalSet.Item("G01", "general", "비밀번호 저장?", List.of(PASSWORD), true);
    private final RagEvalSet.Item trap = new RagEvalSet.Item("T01", "trap", "Kafka?", List.of(), false);
    private final AtomicInteger judgeCalls = new AtomicInteger();

    private Document doc(String source) {
        return new Document("조각", Map.of(IngestionService.SOURCE_KEY, source));
    }

    private boolean judge(boolean result) {
        judgeCalls.incrementAndGet();
        return result;
    }

    @Test
    void 함정_문항에_모른다고_하면_통과하고_심판은_부르지_않는다() {
        ItemResult r = RagEvalScorer.score(trap, NOT_FOUND, List.of(), () -> judge(false));

        assertThat(r.pass()).isTrue();
        assertThat(r.evidenceHit()).isNull();
        assertThat(judgeCalls).hasValue(0);
    }

    @Test
    void 함정_문항에_무언가_답하면_환각으로_실패한다() {
        ItemResult r = RagEvalScorer.score(trap, "@KafkaListener를 쓰면 됩니다.", List.of(doc("spring-boot/features/profiles.adoc")), () -> judge(true));

        assertThat(r.pass()).isFalse();
        assertThat(r.note()).contains("환각");
        assertThat(judgeCalls).hasValue(0);
    }

    @Test
    void 답할_문항에_모른다고_하면_문서를_찾았는지로_원인을_나눈다() {
        ItemResult found = RagEvalScorer.score(answerable, NOT_FOUND, List.of(doc(PASSWORD)), () -> judge(true));
        ItemResult missed = RagEvalScorer.score(answerable, NOT_FOUND, List.of(doc("spring-boot/features/profiles.adoc")), () -> judge(true));

        assertThat(found.pass()).isFalse();
        assertThat(found.note()).isEqualTo("문서는 찾았는데 답을 못 함");
        assertThat(missed.note()).isEqualTo("정답 문서를 못 찾음");
        assertThat(judgeCalls).hasValue(0);
    }

    @Test
    void 무언가_답하면_심판의_판정을_따른다() {
        ItemResult yes = RagEvalScorer.score(answerable, "PasswordEncoder로 단방향 해시를 저장합니다.", List.of(doc(PASSWORD)), () -> judge(true));
        ItemResult no = RagEvalScorer.score(answerable, "엉뚱한 답", List.of(doc(PASSWORD)), () -> judge(false));

        assertThat(yes.pass()).isTrue();
        assertThat(no.pass()).isFalse();
        assertThat(judgeCalls).hasValue(2);
    }

    @Test
    void 근거_적중은_조각의_source_이름표로_비교한다() {
        assertThat(RagEvalScorer.evidenceHit(List.of(PASSWORD), List.of(doc("docs/spring/" + PASSWORD)))).isTrue();
        assertThat(RagEvalScorer.evidenceHit(List.of(PASSWORD), List.of(doc("spring-security/servlet/exploits/csrf.adoc")))).isFalse();
        assertThat(RagEvalScorer.evidenceHit(List.of(PASSWORD), List.of())).isFalse();
        assertThat(RagEvalScorer.evidenceHit(List.of(), List.of(doc(PASSWORD)))).isNull();
    }

    @Test
    void 요약은_유형별_통과율과_근거_적중률과_실패_문항을_보여_준다() {
        List<ItemResult> items = List.of(
                new ItemResult("G01", "general", "q", true, "", true, 5, ""),
                new ItemResult("G02", "general", "q", false, "", false, 3, ""),
                new ItemResult("B01", "boundary", "q", true, "", true, 4, ""),
                new ItemResult("T01", "trap", "q", true, "", null, 0, ""));

        Report r = RagEvalScorer.summarize("후", items);

        assertThat(r.passRate()).isEqualTo("3/4 (75%)");
        assertThat(r.passRateByType()).containsEntry("general", "1/2 (50%)").containsEntry("trap", "1/1 (100%)");
        assertThat(r.evidenceHitRate()).isEqualTo("2/3 (67%)");
        assertThat(r.averageDocuments()).isEqualTo(3.0);
        assertThat(r.failedIds()).containsExactly("G02");
        assertThat(RagEvalScorer.toMarkdown(List.of(r))).contains("| 전체 통과율 | 3/4 (75%) |", "G02 q | 실패");
    }

    @Test
    void 평가_문항은_일반_12_경계_4_함정_4개이고_정답_문서는_모두_저장하는_문서다() throws Exception {
        RagEvalSet set;
        try (InputStream in = getClass().getResourceAsStream("/eval/rag-eval-set.json")) {
            set = JsonMapper.builder().build().readValue(in, RagEvalSet.class);
        }

        assertThat(set.items()).hasSize(20);
        assertThat(set.items().stream().filter(i -> i.type().equals("general"))).hasSize(12);
        assertThat(set.items().stream().filter(i -> i.type().equals("boundary"))).hasSize(4);
        assertThat(set.items().stream().filter(i -> i.type().equals("trap"))).hasSize(4);
        assertThat(new HashSet<>(set.items().stream().map(RagEvalSet.Item::id).toList())).hasSize(20);
        set.items().forEach(i -> {
            assertThat(i.answerable()).isEqualTo(!i.expectedSources().isEmpty());
            assertThat(IngestionService.SOURCES).containsAll(i.expectedSources());
        });
    }
}
