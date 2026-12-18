package com.inspirecamp7.techblog.ai.rag.ingest;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * --demo 인자가 있을 때만 실행한다. (평소 실행에는 임베딩 비용이 들지 않는다)
 *
 *  --demo=chunking                청크 크기 비교 (API 호출 없음)
 *  --demo=ingest                  전체 문서 적재
 *  --demo=ingest --source=경로     문서 1개만 적재
 *  --demo=eval                    RAG 품질 평가 (RagEvalRunner 가 실행한다)
 */
@Component
public class IngestDemoRunner implements ApplicationRunner {

    private final ChunkingDemo chunkingDemo;
    private final IngestionService ingestionService;

    public IngestDemoRunner(ChunkingDemo chunkingDemo, IngestionService ingestionService) {
        this.chunkingDemo = chunkingDemo;
        this.ingestionService = ingestionService;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<String> demos = args.getOptionValues("demo");
        if (demos == null || demos.isEmpty()) {
            return;
        }

        switch (demos.get(0)) {
            case "chunking" -> chunkingDemo.run();
            case "ingest" -> {
                List<String> sources = args.getOptionValues("source");
                if (sources == null || sources.isEmpty()) {
                    ingestionService.ingestAll();
                } else {
                    sources.forEach(ingestionService::ingest);
                }
            }
            case "eval" -> {
                // RagEvalRunner 가 처리한다
            }
            default -> System.out.println("사용 가능: chunking | ingest | eval");
        }
    }
}
