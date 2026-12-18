package com.inspirecamp7.techblog.ai.rag.eval;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.evaluation.RelevancyEvaluator;
import org.springframework.ai.document.Document;
import org.springframework.ai.evaluation.EvaluationRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import com.inspirecamp7.techblog.ai.rag.search.SpringDocRetriever;

import tools.jackson.databind.ObjectMapper;

/**
 * RAG 품질 평가. 정해 둔 문항으로 "문서 찾기 + 근거로 답하기"를 시험하고 채점한다
 *
 * 문항 하나에 OpenAI 를 많아야 세 번 부른다 (검색어 바꾸기 1, 답 1, 심판 1)
 * 챗봇의 Tool 과 대화 기억은 평가하지 않는다. 검색과 답하기 규칙만 챗봇과 같다
 */
@Service
public class RagEvalService {

    private static final Logger log = LoggerFactory.getLogger(RagEvalService.class);

    private final SpringDocRetriever retriever;
    private final ChatClient answerClient;
    private final RelevancyEvaluator judge;
    private final RagEvalSet evalSet;

    public RagEvalService(SpringDocRetriever retriever,
                          ChatClient.Builder builder,
                          ObjectMapper objectMapper,
                          @Value("classpath:prompts/rag-eval-answer.st") Resource answerPrompt,
                          @Value("classpath:eval/rag-eval-set.json") Resource evalSetResource) throws IOException {
        this.retriever = retriever;
        // 답하는 AI : 챗봇과 같은 문서 규칙(근거로만 답하고, 없으면 "확인할 수 없습니다")
        this.answerClient = builder.clone().defaultSystem(answerPrompt, StandardCharsets.UTF_8).build();
        // 심판 AI : "이 질문과 근거에 비춰 이 답이 맞는가"를 YES/NO 로 판정한다 (LLM-as-a-Judge)
        this.judge = new RelevancyEvaluator(builder.clone());
        try (InputStream in = evalSetResource.getInputStream()) {
            this.evalSet = objectMapper.readValue(in, RagEvalSet.class);
        }
    }

    /** translate 가 false 면 질문 그대로, true 면 영어 검색어로 바꿔 찾는다 */
    public RagEvalScorer.Report run(boolean translate) {
        String label = translate ? "후: 영어 검색어로 찾기" : "전: 질문 그대로 찾기";
        List<RagEvalScorer.ItemResult> results = new ArrayList<>();

        for (RagEvalSet.Item item : evalSet.items()) {
            List<Document> docs = retriever.retrieve(item.question(), translate);
            String answer = answer(item.question(), docs);
            RagEvalScorer.ItemResult result = RagEvalScorer.score(item, answer, docs,
                    () -> judge.evaluate(new EvaluationRequest(item.question(), docs, answer)).isPass());
            results.add(result);
            log.info("[{}] {} {} - {} (근거 적중: {}) {}", label, result.id(), result.pass() ? "통과" : "실패",
                    result.note(), result.evidenceHit() == null ? "-" : result.evidenceHit(), result.answerPreview());
        }
        return RagEvalScorer.summarize(label, results);
    }

    private String answer(String question, List<Document> docs) {
        String context = docs.isEmpty()
                ? "(찾은 문서 없음)"
                : docs.stream().map(Document::getText).collect(Collectors.joining("\n---\n"));
        return answerClient.prompt()
                .user("[참고 문서]\n" + context + "\n\n[질문]\n" + question)
                .call()
                .content();
    }
}
