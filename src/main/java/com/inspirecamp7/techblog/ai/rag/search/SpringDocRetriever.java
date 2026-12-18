package com.inspirecamp7.techblog.ai.rag.search;

import com.inspirecamp7.techblog.ai.rag.ingest.IngestionService;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 질문과 관련된 공식 문서 조각을 벡터 DB 에서 찾는다.
 * 순서 : 질문 -> 영어 검색어(QueryTranslator) -> 비슷한 조각 찾기(VectorStore)
 */
@Service
public class SpringDocRetriever {

    private final QueryTranslator queryTranslator;
    private final VectorStore vectorStore;
    private final int topK;           // 많아야 몇 조각을 가져올지
    private final double threshold;   // 이 점수보다 낮은 조각은 버린다

    public SpringDocRetriever(QueryTranslator queryTranslator,
                              VectorStore vectorStore,
                              @Value("${rag.top-k:5}") int topK,
                              @Value("${rag.similarity-threshold:0.4}") double threshold) {
        this.queryTranslator = queryTranslator;
        this.vectorStore = vectorStore;
        this.topK = topK;
        this.threshold = threshold;
    }

    public List<Document> retrieve(String question) {
        return retrieve(question, true);
    }

    // translate 가 false 면 질문을 영어로 바꾸지 않고 그대로 찾는다 (RAG 품질 평가에서 전과 후를 비교할 때 쓴다)
    public List<Document> retrieve(String question, boolean translate) {
        FilterExpressionBuilder b = new FilterExpressionBuilder();
        return vectorStore.similaritySearch(SearchRequest.builder()
                .query(translate ? queryTranslator.toEnglish(question) : question)
                .topK(topK)
                .similarityThreshold(threshold)
                .filterExpression(b.eq(IngestionService.COLLECTION_KEY, IngestionService.COLLECTION).build())
                .build());
    }
}
