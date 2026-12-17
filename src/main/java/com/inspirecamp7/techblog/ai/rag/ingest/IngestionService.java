package com.inspirecamp7.techblog.ai.rag.ingest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * 공식 문서를 벡터 DB에 적재한다.
 * 순서 : 읽기(TextReader) -> 끼워 넣기(AdocIncluder) -> 덜어내기(AdocCleaner) -> 이름표 붙이기 -> 자르기(TokenTextSplitter) -> 임베딩 + 저장(VectorStore)
 */
@Service
public class IngestionService {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);

    // 이름표(메타데이터)의 이름. 검색할 때도 같은 이름으로 찾는다
    public static final String COLLECTION_KEY = "collection";
    public static final String TECH_KEY = "tech";
    public static final String VERSION_KEY = "version";
    public static final String SOURCE_KEY = "source";
    public static final String CHUNK_SIZE_KEY = "chunkSize";

    // 이름표에 들어갈 값
    public static final String COLLECTION = "spring-docs";

    // 기술 이름(문서 경로의 첫 폴더)마다 문서 버전
    private static final Map<String, String> VERSIONS = Map.of(
            "spring-security", "7.0.9",
            "spring-framework", "7.0.11",
            "spring-boot", "4.0.10",
            "spring-data-jpa", "4.0.9"
    );

    // 적재할 문서 (docs/spring 아래 경로)
    public static final List<String> SOURCES = List.of(
            // Security : 비밀번호 저장, 인증, 권한, CSRF, CORS, JWT
            "spring-security/features/authentication/password-storage.adoc",
            "spring-security/servlet/architecture.adoc",
            "spring-security/servlet/authentication/architecture.adoc",
            "spring-security/servlet/authentication/passwords/dao-authentication-provider.adoc",
            "spring-security/servlet/authorization/authorize-http-requests.adoc",
            "spring-security/servlet/authorization/method-security.adoc",
            "spring-security/servlet/exploits/csrf.adoc",
            "spring-security/servlet/integrations/cors.adoc",
            "spring-security/servlet/oauth2/resource-server/jwt.adoc",

            // Framework : 트랜잭션, 롤백, 의존성 주입, 예외 처리
            "spring-framework/data-access/transaction/declarative/annotations.adoc",
            "spring-framework/data-access/transaction/declarative/rolling-back.adoc",
            "spring-framework/core/beans/dependencies/factory-collaborators.adoc",
            "spring-framework/web/webmvc/mvc-controller/ann-exceptionhandler.adoc",

            // Boot : 자동 설정, 설정 파일, 프로필
            "spring-boot/using/auto-configuration.adoc",
            "spring-boot/features/external-config.adoc",
            "spring-boot/features/profiles.adoc",

            // Data JPA : 쿼리 메서드, 트랜잭션, 프로젝션
            "spring-data-jpa/jpa/query-methods.adoc",
            "spring-data-jpa/jpa/transactions.adoc",
            "spring-data-jpa/repositories/projections.adoc"
    );

    // 자르기 설정. 조각 크기만 설정 파일에서 바꿀 수 있다
    private static final int MIN_CHUNK_SIZE_CHARS = 100;
    private static final int MIN_CHUNK_LENGTH_TO_EMBED = 5;
    private static final int MAX_NUM_CHUNKS = 10000;

    private final VectorStore vectorStore;   // 벡터 DB (DataSourceConfig 의 PGvector)
    private final TransactionTemplate vectorTx;  // 벡터 DB 작업을 한 묶음으로 처리한다 (트랜잭션)
    private final Path docsPath;             // 문서 폴더
    private final int chunkSize;             // 조각 크기(토큰)

    // 스프링이 필요한 것을 넣어 준다. 설정이 없으면 콜론 뒤의 기본값을 쓴다
    public IngestionService(VectorStore vectorStore,
                            @Qualifier("vectorDataSource") DataSource vectorDataSource,
                            @Value("${rag.docs-path:docs/spring}") Path docsPath,
                            @Value("${rag.chunk-size:500}") int chunkSize) {
        this.vectorStore = vectorStore;
        this.vectorTx = new TransactionTemplate(new JdbcTransactionManager(vectorDataSource));
        this.docsPath = docsPath;
        this.chunkSize = chunkSize;
    }

    // 목록의 문서를 하나씩 모두 적재한다
    public List<IngestResult> ingestAll() {
        return SOURCES.stream().map(this::ingest).toList();
    }

    // 문서 1개를 적재한다
    public IngestResult ingest(String source) {
        // 목록에 없는 문서는 막는다
        if (!SOURCES.contains(source)) {
            throw new IllegalArgumentException("적재 대상이 아닌 문서: " + source);
        }

        // 경로의 첫 폴더가 기술 이름이다. 예) spring-boot/features/profiles.adoc -> spring-boot
        String tech = source.substring(0, source.indexOf('/'));

        // 1) 읽기 : 파일 1개 = Document 1개
        TextReader reader = new TextReader(new FileSystemResource(docsPath.resolve(source)));

        // 2) 끼워 넣고 덜어내기 : 다른 파일에 있는 설명을 채운 뒤 코틀린, XML, 로그를 뺀다
        List<Document> docs = reader.get().stream()
                .map(d -> d.mutate()
                        .text(AdocCleaner.clean(AdocIncluder.fill(d.getText(), tech, docsPath)))
                        .build())
                .toList();

        // 3) 이름표 붙이기 : TextReader 가 source 를 파일 이름으로 채우므로 읽은 뒤에 넣는다
        docs.forEach(d -> d.getMetadata().putAll(Map.of(
                COLLECTION_KEY, COLLECTION,
                TECH_KEY, tech,
                VERSION_KEY, VERSIONS.get(tech),
                SOURCE_KEY, source,
                CHUNK_SIZE_KEY, String.valueOf(chunkSize)
        )));

        // 4) 자르기 : 이름표는 조각마다 그대로 복사된다
        List<Document> chunks = split(docs);

        // 5) 옛 조각을 지우고 새 조각 저장
        replace(source, chunks);

        log.info("적재 완료: {} - 원본 {}건 -> 청크 {}건 (chunkSize={})",
                source, docs.size(), chunks.size(), chunkSize);
        return new IngestResult(source, docs.size(), chunks.size(), chunkSize);
    }

    // 같은 문서를 다시 적재해도 중복되지 않도록 먼저 지운다
    // 지우기와 저장은 한 묶음이라, 저장에 실패하면 지운 조각도 되돌아온다
    private void replace(String source, List<Document> chunks) {
        FilterExpressionBuilder b = new FilterExpressionBuilder();
        vectorTx.executeWithoutResult(status -> {
            // collection 과 source 가 모두 같은 조각만 지운다
            vectorStore.delete(b.and(b.eq(COLLECTION_KEY, COLLECTION), b.eq(SOURCE_KEY, source)).build());
            // 임베딩(글 -> 숫자 1536개)과 저장이 함께 일어난다. OpenAI 비용이 드는 곳
            vectorStore.add(chunks);
        });
    }

    // 긴 글을 chunkSize 토큰 정도로 자른다
    private List<Document> split(List<Document> docs) {
        TokenTextSplitter splitter = TokenTextSplitter.builder()
                .withChunkSize(chunkSize)                              // 조각 크기
                .withMinChunkSizeChars(MIN_CHUNK_SIZE_CHARS)           // 조각의 최소 글자 수
                .withMinChunkLengthToEmbed(MIN_CHUNK_LENGTH_TO_EMBED)  // 이보다 짧으면 버린다
                .withMaxNumChunks(MAX_NUM_CHUNKS)                      // 최대 조각 수
                .withKeepSeparator(true)                               // 줄바꿈 같은 구분자 유지
                .build();
        return splitter.apply(docs);
    }

    // 적재 결과 : 문서 경로, 읽은 문서 수, 조각 수, 조각 크기
    public record IngestResult(String source, int documents, int chunks, int chunkSize) {}
}
