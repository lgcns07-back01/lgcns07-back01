package com.inspirecamp7.techblog.ai.rag.eval;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * RAG 품질 평가 문항 (resources/eval/rag-eval-set.json)
 * type : general(문서 용어 그대로) · boundary(일상어로) · trap(문서에 없는 주제)
 * trap 은 "확인할 수 없습니다"라고 답해야 통과한다
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RagEvalSet(String description, List<Item> items) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Item(
            String id,
            String type,
            String question,
            List<String> expectedSources,  // 이 문서 중 하나가 검색되면 근거 적중. trap 은 빈 목록
            boolean answerable             // false 면 "확인할 수 없습니다"가 정답
    ) {
    }
}
