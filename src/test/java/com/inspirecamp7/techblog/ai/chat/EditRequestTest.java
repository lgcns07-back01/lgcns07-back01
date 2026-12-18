package com.inspirecamp7.techblog.ai.chat;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

// 질문만 보고 어느 글을 고칠지 정하는 판단을 확인한다. AI 와 DB 는 쓰지 않는다
class EditRequestTest {

    private static Long target(String question, Long lastEdited) {
        return EditRequest.of(question, lastEdited).target();
    }

    @Test
    void 글_번호와_고쳐_달라는_말이_있으면_그_글이다() {
        assertThat(target("3번 글을 더 쉽게 고쳐 줘", null)).isEqualTo(3L);
        assertThat(target("3번 게시글을 더 쉽게 수정해 줘.", null)).isEqualTo(3L);
        assertThat(target("3번 글 더 짧게 해 줘", null)).isEqualTo(3L);
        assertThat(target("3번 글 내용을 123으로 바꿔줘", null)).isEqualTo(3L);
    }

    @Test
    void 번호가_없으면_바로_앞에_고친_글이다() {
        assertThat(target("더 짧게 해 줘", 3L)).isEqualTo(3L);
        assertThat(target("한 번 더 고쳐 줘", 3L)).isEqualTo(3L);
        assertThat(target("더 짧게 해 줘", null)).isNull();
        assertThat(target("5번 글도 고쳐 줘", 3L)).isEqualTo(5L);
    }

    @Test
    void 고쳐_달라는_말이_아니면_글을_열지_않는다() {
        assertThat(target("3번 글 요약해 줘", null)).isNull();
        assertThat(target("1번 글 확인해 줘", null)).isNull();
        assertThat(target("더 쉽게 설명해 줘", 3L)).isNull();
        assertThat(target("3번 글 수정하지 말고 보여 줘", null)).isNull();
        assertThat(target("회원 수정 API 만드는 방법을 글로 써 줘", null)).isNull();
    }

    @Test
    void 참고해서_새_글을_쓰는_부탁은_수정이_아니다() {
        EditRequest request = EditRequest.of("1번 글 참고해서 새 글 써 줘", 3L);

        assertThat(request.newPost()).isTrue();
        assertThat(request.target()).isNull();
    }

    @Test
    void 따옴표_안의_말은_부탁으로_읽지_않는다() {
        EditRequest request = EditRequest.of("3번 글 제목을 '새 글 5번'으로 바꿔 줘", null);

        assertThat(request.newPost()).isFalse();
        assertThat(request.target()).isEqualTo(3L);
        assertThat(request.keepContent()).isTrue();
    }

    @Test
    void 말하지_않은_칸은_원문을_지킨다() {
        assertThat(EditRequest.of("3번 글 내용을 123으로 바꿔줘", null).keepTitle()).isTrue();
        assertThat(EditRequest.of("3번 글 제목만 바꿔 줘", null).keepContent()).isTrue();
        assertThat(EditRequest.of("3번 글 제목은 그대로 두고 고쳐 줘", null).keepTitle()).isTrue();

        EditRequest both = EditRequest.of("3번 글 제목이랑 내용 고쳐 줘", null);
        assertThat(both.keepTitle()).isFalse();
        assertThat(both.keepContent()).isFalse();
    }

    @Test
    void 이어서_고칠_때는_앞에서_바꾼_칸을_되돌리지_않는다() {
        EditRequest request = EditRequest.of("내용만 더 짧게 고쳐 줘", 3L);

        assertThat(request.followUp()).isTrue();
        assertThat(request.keepTitle()).isFalse();
    }

    @Test
    void 질문에_없는_번호를_AI가_고르면_막는다() {
        EditRequest request = EditRequest.of("2번 글 참고해서 3번 글 고쳐 줘", null);

        assertThat(request.target()).isNull();
        assertThat(request.allows(3L)).isTrue();
        assertThat(request.allows(4L)).isFalse();
    }

    @Test
    void 글쓰기_화면_AI_도우미의_질문은_저장된_글을_열지_않는다() {
        EditRequest request = EditRequest.of(
                "현재 편집 중인 제목: 3번 글 고치기\n본문:\n본문\n\n사용자 요청: 고쳐 줘\n새 글 형태(postId:null)로 반환해 줘.", 3L);

        assertThat(request.target()).isNull();
        assertThat(request.newPost()).isTrue();
    }

    @Test
    void 글쓰기_화면_질문은_번호가_있어도_저장된_글을_열지_않고_말하지_않은_칸을_지킨다() {
        EditRequest request = EditRequest.forEditor("3번 글처럼 본문만 더 짧게 고쳐 줘");

        assertThat(request.target()).isNull();
        assertThat(request.newPost()).isTrue();
        assertThat(request.keepTitle()).isTrue();
        assertThat(EditRequest.forEditor("더 쉽게 고쳐 줘").keepTitle()).isFalse();
    }
}
