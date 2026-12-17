package com.inspirecamp7.techblog.ai.rag.ingest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdocIncluderTest {

    @TempDir
    Path docs;  // 테스트가 끝나면 지워지는 임시 폴더

    @Test
    @DisplayName("include 줄을 파일 내용으로 바꾼다")
    void fillsIncludeLine() throws IOException {
        save("spring-data-commons/repositories/intro.adoc", "Projection intro costs $1");
        save("spring-security/partials/servlet/cache.adoc", "RequestCache example");

        String jpa = AdocIncluder.fill(
                "= Title\n\ninclude::{commons}@data-commons::page$repositories/intro.adoc[leveloffset=2]\n\nEnd",
                "spring-data-jpa", docs);
        String security = AdocIncluder.fill("include::partial$servlet/cache.adoc[]", "spring-security", docs);

        assertThat(jpa).isEqualTo("= Title\n\nProjection intro costs $1\n\nEnd");
        assertThat(security).isEqualTo("RequestCache example");
    }

    @Test
    @DisplayName("예제 코드를 넣는 줄이나 보통 문장은 그대로 둔다")
    void keepsOtherLines() {
        String text = "include-code::MyBean[]\nThis page includes examples";

        assertThat(AdocIncluder.fill(text, "spring-boot", docs)).isEqualTo(text);
    }

    @Test
    @DisplayName("파일이 없거나 문서 폴더 밖이면 멈춘다")
    void stopsWhenFileIsMissingOrOutside() throws IOException {
        Path inner = Files.createDirectories(docs.resolve("spring"));
        Files.writeString(docs.resolve("secret.txt"), "secret");  // 문서 폴더(spring) 바로 바깥

        assertThatThrownBy(() -> AdocIncluder.fill("include::partial$nothing.adoc[]", "spring-boot", inner))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> AdocIncluder.fill("include::../../secret.txt[]", "spring-boot", inner))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("적재하는 문서에 채우지 못한 include 줄이 남지 않는다")
    void noIncludeLeftInSources() throws IOException {
        Path realDocs = Path.of("docs/spring");

        for (String source : IngestionService.SOURCES) {
            String tech = source.substring(0, source.indexOf('/'));
            String filled = AdocIncluder.fill(Files.readString(realDocs.resolve(source)), tech, realDocs);

            assertThat(filled).as(source).doesNotContainPattern("(?m)^include::");
        }
    }

    private void save(String path, String text) throws IOException {
        Path file = docs.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }
}
