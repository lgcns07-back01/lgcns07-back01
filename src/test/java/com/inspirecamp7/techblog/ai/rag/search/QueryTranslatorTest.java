package com.inspirecamp7.techblog.ai.rag.search;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// OpenAI 없이 검색어에서 군말을 지우는 부분만 확인한다
class QueryTranslatorTest {

    @Test
    void 검색어_끝에_붙은_Spring_documentation은_지운다() {
        assertThat(QueryTranslator.withoutGenericWords("Kafka consumer creation Spring documentation"))
                .isEqualTo("Kafka consumer creation");
    }

    @Test
    void 공식_문서나_레퍼런스_가이드라는_말도_지운다() {
        assertThat(QueryTranslator.withoutGenericWords("JWT validation in the official Spring docs"))
                .isEqualTo("JWT validation");
        assertThat(QueryTranslator.withoutGenericWords("Spring Security reference guide password encoding"))
                .isEqualTo("Spring Security password encoding");
    }

    @Test
    void 기술_이름은_그대로_둔다() {
        assertThat(QueryTranslator.withoutGenericWords("How to securely store passwords in Spring"))
                .isEqualTo("How to securely store passwords in Spring");
        assertThat(QueryTranslator.withoutGenericWords("@Transactional rollback rules for checked exceptions"))
                .isEqualTo("@Transactional rollback rules for checked exceptions");
    }

    @Test
    void 이름에_들어간_Docs나_주소의_docs는_지우지_않는다() {
        assertThat(QueryTranslator.withoutGenericWords("Spring REST Docs integration with MockMvc"))
                .isEqualTo("Spring REST Docs integration with MockMvc");
        assertThat(QueryTranslator.withoutGenericWords("How to use Spring REST Docs"))
                .isEqualTo("How to use Spring REST Docs");
        assertThat(QueryTranslator.withoutGenericWords("springdoc-openapi /v3/api-docs endpoint configuration"))
                .isEqualTo("springdoc-openapi /v3/api-docs endpoint configuration");
        assertThat(QueryTranslator.withoutGenericWords("Getting Started guide for Spring Boot"))
                .isEqualTo("Getting Started guide for Spring Boot");
    }

    @Test
    void 지우고_남는_게_없으면_원래_검색어를_쓴다() {
        assertThat(QueryTranslator.withoutGenericWords("Spring documentation"))
                .isEqualTo("Spring documentation");
    }

    @Test
    void 웹_검색처럼_붙인_site와_주소는_지운다() {
        assertThat(QueryTranslator.withoutGenericWords("Kafka consumer creation site:spring.io/docs"))
                .isEqualTo("Kafka consumer creation");
        assertThat(QueryTranslator.withoutGenericWords("password storage site:docs.spring.io"))
                .isEqualTo("password storage");
        assertThat(QueryTranslator.withoutGenericWords("CSRF protection https://docs.spring.io/spring-security/reference/"))
                .isEqualTo("CSRF protection");
    }

    @Test
    void 단어_안에_든_site나_주소_모양이_아닌_것은_그대로_둔다() {
        assertThat(QueryTranslator.withoutGenericWords("cross-site request forgery protection"))
                .isEqualTo("cross-site request forgery protection");
        assertThat(QueryTranslator.withoutGenericWords("springdoc-openapi /v3/api-docs endpoint configuration"))
                .isEqualTo("springdoc-openapi /v3/api-docs endpoint configuration");
    }
}
