package com.inspirecamp7.techblog.ai.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse.EditPreview;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.domain.post.exception.PostErrorCode;
import com.inspirecamp7.techblog.global.exception.BusinessException;

// DB 와 OpenAI 없이 보관함만 확인한다
class ChatToolRecordTest {

    private static final Long ME = 7L;
    private static final Long OTHER = 8L;

    private final ChatToolRecord record = new ChatToolRecord();

    private EditPreview preview(Long postId) {
        return new EditPreview(UUID.randomUUID(), postId, 0L, LocalDateTime.of(2026, 12, 18, 9, 40, 0, 123456000), 3L,
                "기존 제목", "기존 본문", Instant.parse("2026-12-18T01:10:00Z"));
    }

    @Test
    void 같은_질문에서_같은_글을_두_번_열면_번호표는_하나다() {
        AtomicInteger opened = new AtomicInteger();

        EditPreview first = record.openEdit(ME, 1L, () -> {
            opened.incrementAndGet();
            return preview(1L);
        });
        EditPreview second = record.openEdit(ME, 1L, () -> {
            opened.incrementAndGet();
            return preview(1L);
        });

        assertThat(opened).hasValue(1);
        assertThat(second).isSameAs(first);
    }

    @Test
    void 다른_글은_번호표를_따로_받는다() {
        EditPreview one = record.openEdit(ME, 1L, () -> preview(1L));
        EditPreview two = record.openEdit(ME, 2L, () -> preview(2L));

        assertThat(two.requestId()).isNotEqualTo(one.requestId());
        assertThat(record.findEdit(ME, 1L)).contains(one);
        assertThat(record.findEdit(ME, 2L)).contains(two);
    }

    @Test
    void 수정용으로_열지_않은_글은_번호표가_없다() {
        record.openEdit(ME, 1L, () -> preview(1L));

        assertThat(record.findEdit(ME, 2L)).isEmpty();
        assertThat(record.findEdit(OTHER, 1L)).isEmpty();
        assertThat(record.findEdit(ME, null)).isEmpty();
    }

    @Test
    void 열다가_오류가_나면_적지_않고_다음에_다시_받는다() {
        assertThatThrownBy(() -> record.openEdit(ME, 3L, () -> {
            throw new BusinessException(DraftErrorCode.DRAFT_INVALID_ORIGINAL_POST);
        })).isInstanceOf(BusinessException.class);

        assertThat(record.findEdit(ME, 3L)).isEmpty();
        EditPreview retry = record.openEdit(ME, 3L, () -> preview(3L));
        assertThat(record.findEdit(ME, 3L)).contains(retry);
    }

    @Test
    void 남의_글이라_거절되면_이유를_적고_오류는_그대로_던진다() {
        assertThatThrownBy(() -> record.openEdit(ME, 3L, () -> {
            throw new BusinessException(DraftErrorCode.DRAFT_INVALID_ORIGINAL_POST);
        })).isInstanceOf(BusinessException.class);

        assertThat(record.refusal()).contains(ChatToolRecord.NOT_MY_POST);
    }

    @Test
    void 없는_글이라_거절되면_글_번호와_함께_적는다() {
        assertThatThrownBy(() -> record.openEdit(ME, 99L, () -> {
            throw new BusinessException(PostErrorCode.NOT_FOUND);
        })).isInstanceOf(BusinessException.class);

        assertThat(record.refusal()).hasValueSatisfying(reason -> assertThat(reason).contains("99번"));
    }

    @Test
    void 거절이_없으면_빈_값이다() {
        record.openEdit(ME, 1L, () -> preview(1L));

        assertThat(record.refusal()).isEmpty();
    }

    @Test
    void 읽은_글을_그대로_옮긴_초안은_고치지_않은_것으로_본다() {
        record.rememberRead(1L, "JPA 연관관계 메모", "부서와 학생은 1:N 관계다.\r\n");

        assertThat(record.isUnchangedCopy(" JPA 연관관계 메모", "부서와 학생은 1:N 관계다.")).isTrue();
        assertThat(record.isUnchangedCopy("JPA 연관관계 메모", "부서와 학생은 1:N 관계다. fetch join을 썼다.")).isFalse();
    }

    @Test
    void 수정용으로_연_글을_그대로_돌려준_초안도_고치지_않은_것으로_본다() {
        record.openEdit(ME, 1L, () -> preview(1L));

        assertThat(record.isUnchangedCopy("기존 제목", "기존 본문")).isTrue();
        assertThat(record.isUnchangedCopy("새 제목", "기존 본문")).isFalse();
    }

    @Test
    void 아무_글도_안_읽었으면_새_초안은_그대로_둔다() {
        assertThat(record.isUnchangedCopy("새 글", "새 본문")).isFalse();
        assertThat(record.isUnchangedCopy(null, null)).isFalse();
    }

    @Test
    void 도구는_toolContext_에서_같은_보관함을_꺼낸다() {
        ToolContext context = new ToolContext(record.toToolContext());

        assertThat(ChatToolRecord.from(context)).isSameAs(record);
    }

    @Test
    void 보관함_없이_불리면_빈_보관함을_준다() {
        ChatToolRecord empty = ChatToolRecord.from(new ToolContext(Map.of()));

        assertThat(empty).isNotSameAs(record);
        assertThat(empty.findEdit(ME, 1L)).isEmpty();
        assertThat(ChatToolRecord.from(null).findEdit(ME, 1L)).isEmpty();
    }
}
