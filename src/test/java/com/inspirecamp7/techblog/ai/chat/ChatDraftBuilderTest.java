package com.inspirecamp7.techblog.ai.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.inspirecamp7.techblog.ai.chat.ChatDraftBuilder.LinkedDraft;
import com.inspirecamp7.techblog.ai.chat.ChatDraftBuilder.Outcome;
import com.inspirecamp7.techblog.ai.tool.ChatToolRecord;
import com.inspirecamp7.techblog.domain.draft.dto.DraftResponse.EditPreview;
import com.inspirecamp7.techblog.domain.draft.exception.DraftErrorCode;
import com.inspirecamp7.techblog.global.exception.BusinessException;

// DB 와 OpenAI 없이 초안 번호를 붙이는 판단만 확인한다
class ChatDraftBuilderTest {

    private static final Long ME = 7L;
    private static final Long OTHER = 8L;
    private static final UUID NEW_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID EDIT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final LocalDateTime BASE = LocalDateTime.of(2026, 12, 18, 9, 40, 0, 123456000);

    private final ChatDraftBuilder builder = new ChatDraftBuilder(() -> NEW_ID);
    private final ChatToolRecord record = new ChatToolRecord();

    private void openMyPost(Long postId) {
        record.openEdit(ME, postId, () -> new EditPreview(EDIT_ID, postId, 0L, BASE, 3L, "기존 제목", "기존 본문",
                Instant.parse("2026-12-18T01:10:00Z")));
    }

    @Test
    void 새_글_초안에는_새_번호를_붙이고_원문_시각은_비운다() {
        Outcome outcome = builder.build(ME, null, "JWT 정리", "JWT는 서명된 토큰이다.", record);

        assertThat(outcome.draft()).isEqualTo(new LinkedDraft(NEW_ID, null, null, "JWT 정리", "JWT는 서명된 토큰이다."));
        assertThat(outcome.notice()).isEqualTo(ChatDraftBuilder.DRAFT_GUIDE);
    }

    @Test
    void 새_글_초안은_만들_때마다_번호가_다르다() {
        ChatDraftBuilder realBuilder = new ChatDraftBuilder();

        UUID first = realBuilder.build(ME, null, "제목", "본문 하나", record).draft().requestId();
        UUID second = realBuilder.build(ME, null, "제목", "본문 둘", record).draft().requestId();

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void 이번_질문에서_수정용으로_연_내_글이면_보관함의_번호와_시각을_쓴다() {
        openMyPost(1L);

        Outcome outcome = builder.build(ME, 1L, "고친 제목", "고친 본문", record);

        assertThat(outcome.draft()).isEqualTo(new LinkedDraft(EDIT_ID, 1L, BASE, "고친 제목", "고친 본문"));
        assertThat(outcome.notice()).isEqualTo(ChatDraftBuilder.DRAFT_GUIDE);
    }

    @Test
    void 수정용으로_열지_않은_글_번호면_초안을_주지_않고_다시_확인하게_한다() {
        openMyPost(1L);

        Outcome outcome = builder.build(ME, 2L, "고친 제목", "고친 본문", record);

        assertThat(outcome.draft()).isNull();
        assertThat(outcome.notice()).isEqualTo(ChatDraftBuilder.CHECK_TARGET);
    }

    @Test
    void 남의_글이라_열지_못했으면_초안을_주지_않는다() {
        assertThatThrownBy(() -> record.openEdit(ME, 3L, () -> {
            throw new BusinessException(DraftErrorCode.DRAFT_INVALID_ORIGINAL_POST);
        })).isInstanceOf(BusinessException.class);

        Outcome outcome = builder.build(ME, 3L, "남의 글 제목", "남의 글 본문", record);

        assertThat(outcome.draft()).isNull();
    }

    @Test
    void 다른_사람이_연_번호표는_쓰지_않는다() {
        openMyPost(1L);

        Outcome outcome = builder.build(OTHER, 1L, "고친 제목", "고친 본문", record);

        assertThat(outcome.draft()).isNull();
    }

    @Test
    void 읽기만_한_글을_그대로_옮긴_초안은_주지_않는다() {
        record.rememberRead(1L, "JPA 연관관계 메모", "부서와 학생은 1:N 관계다.");

        Outcome withNumber = builder.build(ME, 1L, "JPA 연관관계 메모", "부서와 학생은 1:N 관계다.", record);
        Outcome withoutNumber = builder.build(ME, null, "JPA 연관관계 메모", "부서와 학생은 1:N 관계다.", record);

        assertThat(withNumber).isEqualTo(new Outcome(null, null));
        assertThat(withoutNumber).isEqualTo(new Outcome(null, null));
    }

    @Test
    void 수정용으로_열었는데_고친_게_없으면_주지_않는다() {
        openMyPost(1L);

        Outcome outcome = builder.build(ME, 1L, "기존 제목", "기존 본문", record);

        assertThat(outcome.draft()).isNull();
        assertThat(outcome.notice()).isNull();
    }

    @Test
    void 제목이나_본문이_없으면_초안도_안내도_없다() {
        assertThat(builder.build(ME, null, null, "본문", record)).isEqualTo(new Outcome(null, null));
        assertThat(builder.build(ME, null, "제목", " ", record)).isEqualTo(new Outcome(null, null));
    }

    @Test
    void 안내는_답_끝에_한_번만_붙인다() {
        Outcome outcome = builder.build(ME, null, "제목", "본문", record);

        assertThat(outcome.appendTo("초안을 작성했습니다."))
                .isEqualTo("초안을 작성했습니다.\n\n" + ChatDraftBuilder.DRAFT_GUIDE);
        assertThat(outcome.appendTo("초안입니다. 임시저장도 할 수 있어요.")).isEqualTo("초안입니다. 임시저장도 할 수 있어요.");
        assertThat(new Outcome(null, null).appendTo("그냥 답")).isEqualTo("그냥 답");
    }
}
