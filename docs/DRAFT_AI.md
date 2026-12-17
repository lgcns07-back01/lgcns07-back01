# AI 담당자에게 요청하는 Draft 연동

기존 `POST /api/ai/chat`의 미리보기에 저장용 필드를 추가해 주세요. 사용자가 **임시저장**을 누르면 화면에서 `POST /api/drafts`를 호출합니다. 채팅만으로 저장하거나 발행하지 않습니다.

## 1. 수정할 원문을 읽을 때

[PostAiTools.getMyPostForEdit](../src/main/java/com/inspirecamp7/techblog/ai/tool/PostAiTools.java)에서 [DraftPreviewService](../src/main/java/com/inspirecamp7/techblog/domain/draft/service/DraftPreviewService.java)를 주입받아 아래와 같이 호출해 주세요.

```java
DraftResponse.EditPreview preview = draftPreviewService.openEdit(currentUserId(), postId);
```

- 인증 객체에서 사용자 ID를 얻습니다. 도구 인자로는 글 번호만 받습니다. 글 번호가 없으면 기존 안내를 유지합니다.
- Draft가 원문을 한 번 읽어 작성자를 확인합니다. `POST_001`이면 없는 글, `DRAFT_005`이면 본인 글만 수정할 수 있다고 안내합니다. 그 외 오류는 그대로 전파합니다.
- 모델에는 반환된 `originalPostId()`, `title()`, `content()`만 전달합니다. 별도 조회 결과를 섞으면 모델이 읽은 내용과 기준 시각이 어긋납니다. 모델이 UUID나 시각을 만들게 하지 않습니다.
- 이번 `ChatService.chat` 호출에서만 사용할 보관 객체를 만들고 Spring AI의 `toolContext`로 도구에 전달해 주세요. 사용자와 원문 ID별로 최초 성공한 `EditPreview`를 보관하고, 같은 호출 안에서 같은 글을 다시 요청하면 그 값을 재사용합니다. 싱글턴 필드나 대화 메모리에 남기지 않습니다.
- 일반 조회·참고·요약에는 기존 `getPostDetail`을 사용합니다. 모델 응답을 기다리는 동안 DB 트랜잭션을 열어두지 않습니다.

## 2. 미리보기를 반환할 때

[ChatService](../src/main/java/com/inspirecamp7/techblog/ai/chat/ChatService.java)에서 결과를 확인한 뒤 [DraftPostDto](../src/main/java/com/inspirecamp7/techblog/ai/chat/dto/ChatResponseData.java)에 `UUID requestId`와 `LocalDateTime basePostUpdatedAt`을 추가해 주세요. 기존 `postId`, `title`, `content` 필드는 유지합니다.

| 결과 | `data.draft` 처리 |
|---|---|
| 새 글 또는 참고만 한 글 | 서버에서 미리보기마다 `UUID.randomUUID()`를 한 번 호출합니다. `postId`와 `basePostUpdatedAt`은 null입니다. |
| 명시적으로 요청한 수정안 | 이번 호출에서 인증 사용자와 `payload.postId()`가 일치하는 미리보기의 `requestId()`, `originalPostId()`, `basePostUpdatedAt()`을 사용합니다. 제목·본문은 생성 결과를 사용합니다. |
| 대상 불일치, 조회 기록 없는 수정안, 수정 의도 불명확 | 저장 가능한 수정안을 반환하지 않습니다. 대상을 다시 확인하도록 안내합니다. |
| 일반 답변, 요약, 생성 실패 | `draft`는 null입니다. |

같은 `conversationId`에서도 생성 요청마다 별도 UUID가 필요합니다. 대화 ID로 미리보기를 찾거나 이전 응답의 UUID를 새 응답에 재사용하지 마세요.

## 3. 화면에서 저장할 때

채팅 응답의 `data.draft` 예시입니다.

```json
{
  "requestId": "970ebec6-42a2-4167-b4fd-83e721d7d981",
  "postId": 15,
  "basePostUpdatedAt": "2026-12-17T09:40:00.123456",
  "title": "트랜잭션 전파 방식",
  "content": "수정한 본문"
}
```

`POST /api/drafts`에는 `postId`를 `originalPostId`로 옮기고 나머지 필드를 그대로 전달합니다. `categoryId`는 선택입니다. 시각 문자열은 JavaScript `Date`로 변환하면 마이크로초가 사라집니다. 저장 버튼을 누르거나 요청을 재시도할 때 UUID를 다시 만들지 않습니다.

```json
{
  "requestId": "970ebec6-42a2-4167-b4fd-83e721d7d981",
  "originalPostId": 15,
  "basePostUpdatedAt": "2026-12-17T09:40:00.123456",
  "categoryId": null,
  "title": "트랜잭션 전파 방식",
  "content": "수정한 본문"
}
```

## 보관과 복구

- MariaDB `draft_edit_previews`에 UUID, 사용자 ID, 원문 ID, 조회한 원문의 수정 시각, 만료 시각만 저장합니다. 원문을 읽고 발급한 때부터 **30분**이 지나면 무효입니다. 만료된 행은 10분 간격으로 정리합니다.
- 최초 저장에 성공하면 같은 트랜잭션에서 기록을 삭제합니다. 저장이 롤백되면 만료 전까지 재시도할 수 있습니다. 저장된 초안은 만료되지 않습니다. 응답을 잃어버리면 같은 요청을 다시 보내 기존 `draftId`를 받습니다.
- 기록이 없거나 만료·불일치하면 `409 DRAFT_007`입니다. 입력한 내용을 보존하고 원문을 다시 확인하도록 안내하세요. 최신 시각만 다시 받아 예전 수정안에 붙이지 않습니다.
- 원문이 조회 이후 변경됐더라도 최초 저장은 가능하며, 발행 시 `409 DRAFT_003`으로 원문 덮어쓰기를 차단합니다. 원문이 삭제된 수정안은 `409 DRAFT_004`입니다.

## 연결 후 확인할 사례

1. 한 대화에서 같은 글을 두 번 수정해도 각각 다른 UUID가 발급되고 각 응답을 따로 저장할 수 있습니다.
2. 타인의 글, 참고 글, 이전 호출에서만 읽은 글, 모델이 임의로 고른 글은 수정 대상으로 연결되지 않습니다.
3. 같은 미리보기의 저장을 재시도하면 초안 한 건만 남습니다. 소수점 이하 6자리 시각이 그대로 전달됩니다.
4. 생성 도중 원문을 변경하면 수정안에 예전 시각이 남고 발행 시 충돌합니다.
