package com.inspirecamp7.techblog.ai.chat;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 질문에서 "어느 글을 고쳐 달라는지"를 읽어 낸다. AI 를 부르기 전에 서버가 정한다.
 * AI 에게만 맡기면 글 번호를 빼먹거나, 수정용 도구를 다시 부르지 않을 때가 있다.
 *
 * @param target      고칠 글 번호. 서버가 정할 수 없으면 null (AI 가 도구로 찾는다)
 * @param numbers     질문에 나온 글 번호. AI 가 엉뚱한 글을 고르지 않았는지 볼 때 쓴다
 * @param newPost     새 글을 써 달라는 질문. 다른 글을 참고만 해도 수정안이 되지 않게 한다
 * @param followUp    같은 대화에서 방금 고친 글을 이어서 고치는 질문
 * @param keepTitle   본문만 바꾸라고 했다. 제목은 원문 그대로 둔다
 * @param keepContent 제목만 바꾸라고 했다. 본문은 원문 그대로 둔다
 */
record EditRequest(Long target, Set<Long> numbers, boolean newPost, boolean followUp,
                   boolean keepTitle, boolean keepContent) {

    // 글쓰기 화면의 AI 도우미는 편집기 내용과 이 안내를 함께 보낸다. 저장된 글을 열지 않는다
    private static final String EDITOR_MARK = "(postId:null)";

    private static final Pattern QUOTED = Pattern.compile("'[^']*'|\"[^\"]*\"|‘[^’]*’|“[^”]*”");
    private static final Pattern NUMBER = Pattern.compile("(?<![\\d.\\-])(\\d{1,18})\\s*번(?!째|\\s*(?:반복|이상|정도|씩))");
    private static final Pattern NEW_POST = Pattern.compile(
            "(?:새(?:로운)?|별도의?)\\s*(?:게시)?글(?!\\s*(?:로|으로)\\s)|새로\\s*(?:글|써|쓰|작성)|신규\\s*(?:작성|글)");
    private static final Pattern EDIT = Pattern.compile(
            "고쳐|고치|수정|편집|바꿔|바꾸|변경|다듬|개선|보완|줄여|늘려|추가해|빼\\s*줘|지워");
    // "더 짧게 해 줘"처럼 고치라는 말 없이 부탁하는 경우
    private static final Pattern ADJUST = Pattern.compile("(?:더|좀|조금)\\s*(?:더\\s*)?(?:쉽|짧|길|자세|간단|간결|친절|정중)");
    private static final Pattern NOT_EDIT = Pattern.compile(
            "(?:고치|바꾸|수정하|변경하|편집하)지\\s*(?:마|말)|(?:수정|변경|편집|개선)\\s*(?:방법|내역|이력|여부)");
    private static final Pattern ASK = Pattern.compile("설명|요약|알려|보여|뭐야|무엇");
    private static final Pattern TITLE = Pattern.compile("제목");
    private static final Pattern BODY = Pattern.compile("내용|본문");
    private static final String UNTOUCHED = "\\s*(?:은|는|을|를)?\\s*(?:그대로|빼고|말고|놔두|놔둬|두고|유지)";
    private static final Pattern TITLE_UNTOUCHED = Pattern.compile("제목" + UNTOUCHED);
    private static final Pattern BODY_UNTOUCHED = Pattern.compile("(?:내용|본문)" + UNTOUCHED);

    /** @param lastEdited 같은 대화에서 바로 앞에 수정안을 준 글 번호. 없으면 null */
    static EditRequest of(String question, Long lastEdited) {
        if (question.contains(EDITOR_MARK)) {
            return new EditRequest(null, Set.of(), true, false, false, false);
        }
        // 따옴표 안은 바꿀 값이나 글 제목이다. 그 안의 "새 글", "3번"을 부탁으로 읽지 않는다
        String text = QUOTED.matcher(question).replaceAll(" ");
        Set<Long> numbers = numbersIn(text);
        boolean newPost = NEW_POST.matcher(text).find();

        boolean verb = EDIT.matcher(text).find();
        boolean adjust = ADJUST.matcher(text).find() && !ASK.matcher(text).find();
        boolean editing = !newPost && (verb || adjust) && !NOT_EDIT.matcher(text).find();

        Long target = null;
        if (editing && numbers.size() == 1) {
            target = numbers.iterator().next();
        } else if (editing && numbers.isEmpty()) {
            target = lastEdited;
        }
        boolean followUp = target != null && target.equals(lastEdited);

        // 이어서 고칠 때는 앞 초안에서 이미 바꾼 칸을 원문으로 되돌리면 안 된다
        boolean first = target != null && !followUp;
        boolean keepTitle = first && keepsTitle(text);
        boolean keepContent = first && !keepTitle && keepsContent(text);
        return new EditRequest(target, numbers, newPost, followUp, keepTitle, keepContent);
    }

    // 글쓰기 화면의 AI 도우미 질문. 화면에 있는 글만 고치고 저장된 글은 열지 않는다
    static EditRequest forEditor(String question) {
        String text = QUOTED.matcher(question).replaceAll(" ");
        boolean keepTitle = keepsTitle(text);
        return new EditRequest(null, Set.of(), true, false, keepTitle, !keepTitle && keepsContent(text));
    }

    private static boolean keepsTitle(String text) {
        return TITLE_UNTOUCHED.matcher(text).find() || (BODY.matcher(text).find() && !TITLE.matcher(text).find());
    }

    private static boolean keepsContent(String text) {
        return BODY_UNTOUCHED.matcher(text).find() || (TITLE.matcher(text).find() && !BODY.matcher(text).find());
    }

    // 질문에 글 번호가 있는데 AI 가 다른 글을 골랐으면 false
    boolean allows(Long postId) {
        return postId == null || numbers.isEmpty() || numbers.contains(postId);
    }

    private static Set<Long> numbersIn(String text) {
        Set<Long> found = new LinkedHashSet<>();
        Matcher matcher = NUMBER.matcher(text);
        while (matcher.find()) {
            found.add(Long.parseLong(matcher.group(1)));
        }
        return found;
    }
}
