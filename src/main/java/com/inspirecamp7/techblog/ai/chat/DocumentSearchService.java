package com.inspirecamp7.techblog.ai.chat;

import com.inspirecamp7.techblog.ai.chat.dto.DocumentSearchResponseData;
import com.inspirecamp7.techblog.ai.chat.dto.DocumentSearchResponseData.SearchItem;
import java.util.List;
import java.util.Map;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class DocumentSearchService {

    private final VectorStore vectorStore;

    public DocumentSearchService(ObjectProvider<VectorStore> vectorStoreProvider) {
        this.vectorStore = vectorStoreProvider.getIfAvailable();
    }

    public DocumentSearchResponseData search(String q, int topK, double threshold, String tech) {
        if (vectorStore == null) {
            return new DocumentSearchResponseData(List.of());
        }

        SearchRequest.Builder builder = SearchRequest.builder()
                .query(q)
                .topK(topK)
                .similarityThreshold(threshold);

        if (StringUtils.hasText(tech)) {
            FilterExpressionBuilder b = new FilterExpressionBuilder();
            builder.filterExpression(b.eq("tech", tech.trim()).build());
        }

        List<Document> docs = vectorStore.similaritySearch(builder.build());
        if (docs == null || docs.isEmpty()) {
            return new DocumentSearchResponseData(List.of());
        }

        List<SearchItem> items = docs.stream()
                .map(doc -> {
                    Map<String, Object> meta = doc.getMetadata();
                    double score = doc.getScore() != null ? doc.getScore() : 0.0;
                    String rawText = doc.getText() != null ? doc.getText() : "";
                    String preview = rawText.length() > 200 ? rawText.substring(0, 200) : rawText;

                    return new SearchItem(
                            score,
                            preview,
                            stringMeta(meta, "source"),
                            stringMeta(meta, "tech"),
                            stringMeta(meta, "version")
                    );
                })
                .toList();

        return new DocumentSearchResponseData(items);
    }

    private String stringMeta(Map<String, Object> meta, String key) {
        Object value = meta.get(key);
        return value != null ? value.toString() : "";
    }
}