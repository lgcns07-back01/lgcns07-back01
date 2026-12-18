# AI 담당자 구현 명세 — 채팅에서 작성안과 수정안 반환

## 목표와 담당 범위

사용자가 채팅에서 본인 글 수정을 요청하면 모델이 실제로 읽은 원문에 대응하는 일회용 조회 기록을 작성안에 붙인다. 편집기가 이 기록으로 수정안을 처음 저장한다. 이 문서의 채팅 응답은 **AI 담당자가 구현할 계약**이다. 아래 예시로 프론트엔드와 독립적으로 개발할 수 있다.

| 담당 | 구현할 부분 |
|---|---|
| AI | `PostAiTools.getMyPostForEdit`, `ChatService`, `ChatResponseData.DraftPostDto`, 도구 호출 범위와 응답 매핑 테스트 |
| Draft 백엔드 | `DraftPreviewService.openEdit`, 소유권 검사, 조회 기록 발급·연장·소비, 초안 저장과 발행 |
| 프론트엔드 | 채팅 결과 전달, 편집기 적용, 활성 편집 중 연장, 사용자가 선택한 저장·발행과 충돌 복구 |

채팅 한 번은 작성안 제안으로 끝난다. AI 서비스에서 초안 생성·수정·발행 API를 호출하지 않는다. 실제 저장은 사용자의 버튼 동작으로 시작한다.

## 1. 채팅 HTTP 계약

`POST /api/ai/chat`에 `Authorization: Bearer <accessToken>`과 `Content-Type: application/json`을 사용한다. 기존 요청을 유지한다. `question`은 공백만으로 구성할 수 없고 최대 1,000자다. `conversationId`는 선택이며 최대 64자다. 대화 ID는 저장 요청 ID와 별개다.

```json
{"question":"내 15번 글을 처음 배우는 사람도 이해할 수 있게 수정해 줘.","conversationId":"chat-7"}
```

성공은 `200`이다. 본인 글 수정에 성공한 응답 예시는 다음과 같다.

```json
{
  "data": {
    "answer": "15번 글의 수정안을 작성했습니다.",
    "sources": [],
    "draft": {
      "postId": 15,
      "title": "트랜잭션 입문",
      "content": "수정한 본문",
      "requestId": "970ebec6-42a2-4167-b4fd-83e721d7d981",
      "basePostUpdatedAt": "2026-12-18T10:00:00.123456",
      "postVersion": 0,
      "categoryId": 3,
      "expiresAt": "2026-12-18T01:40:00Z"
    }
  }
}
```

새 글을 작성하거나 다른 글을 참고해 별도 글을 작성한 경우의 `data.draft`는 다음과 같다.

```json
{
  "postId": null,
  "title": "별도의 새 글",
  "content": "새 글 본문",
  "requestId": "9f1af998-f054-4077-86f1-ef0b46a83fa3",
  "basePostUpdatedAt": null,
  "postVersion": null,
  "categoryId": null,
  "expiresAt": null
}
```

질문, 조회, 요약, 거부 또는 안전하게 연결할 수 없는 수정 요청에서는 `data.draft`를 `null`로 보낸다. `answer`는 사용자에게 보여 줄 문자열, `sources`는 `{source: string, tech: string, version: string}`의 배열이다. 기존 출처와 예제 코드 표시 처리를 유지한다. 모든 예시의 키를 그대로 사용하고 값이 없는 필드는 명시적으로 `null`로 보낸다.

## 2. 원문 조회와 모델 호출

구현 위치는 `src/main/java/com/inspirecamp7/techblog` 아래의 `ai/tool/PostAiTools.java`, `ai/chat/ChatService.java`, `ai/chat/dto/ChatResponseData.java`다. `PostAiTools`에 `com.inspirecamp7.techblog.domain.draft.service.DraftPreviewService`를 생성자로 주입하고 같은 프로세스에서 아래 메서드를 호출한다. `DraftResponse`는 `com.inspirecamp7.techblog.domain.draft.dto`에 있다.

```java
DraftResponse.EditPreview preview = draftPreviewService.openEdit(userId, postId);
```

1. `ChatService.chat` 한 번마다 인증된 `CustomUserDetails.getId()`를 읽고 이번 요청에서만 쓸 보관 객체를 만든다. `ChatClient`의 `toolContext`를 통해 `PostAiTools`에 전달한다. 도구가 실행되는 스레드에 사용자 정보가 남아 있을 것이라고 가정하지 않는다. 모델의 도구 입력은 대상 글 번호로 제한한다.
2. 사용자가 명시적으로 특정 원문을 고치려고 할 때 `getMyPostForEdit`을 사용한다. 글 번호가 없거나 수정 대상을 확정할 수 없으면 질문으로 확인하고 `draft: null`을 반환한다. 요청에 명시된 대상과 도구가 읽은 대상이 일치해야 한다. 참고·요약에는 일반 읽기 도구를 사용하고 편집 기록을 만들지 않는다.
3. 보관 객체에 `(userId, postId)`별로 첫 번째 성공한 `EditPreview`를 저장한다. 같은 호출 안에서 동일 대상을 다시 읽으면 그 객체를 재사용한다. 도구가 병렬 실행돼도 같은 키로 두 번 발급되지 않도록 한다. 별도 채팅 요청마다 새 객체를 만들며 대화 기록, 싱글턴 필드, 전역 맵이나 모델 입력에 조회 기록을 보관하지 않는다.
4. 모델에는 `preview.originalPostId()`, `preview.title()`, `preview.content()`만 전달한다. 별도 게시글 상세 조회와 섞지 않는다. 원문 읽기 트랜잭션은 `openEdit`이 반환할 때 끝나야 한다. 모델의 응답을 기다리는 동안 트랜잭션을 열어 두지 않는다.
5. 결과를 매핑할 때 `AiDraftPayload`의 제목과 본문이 모두 유효한지 확인한다. 수정은 이번 호출에서 확인한 대상, `payload.postId()`, 보관한 원문 ID 세 값이 일치할 때만 허용한다. 모델이 만들어 낸 번호, 다른 사용자의 글, 이전 호출에서만 읽은 번호, 불명확한 복수 대상, 수정 요청인데 대상이 누락된 경우에는 `draft: null`과 확인 안내를 준다. 실패한 수정을 자동으로 새 글로 바꾸지 않는다.
6. 본문을 편집기에서 직접 제공한 다듬기 요청은 별도 원문을 열 필요가 없다. 이 경우 새 글 형태로 텍스트를 반환한다. 이미 열린 편집기의 원문 기준과 초안 ID를 지키는 처리는 프론트엔드가 맡는다.

### DTO 필드와 값의 출처

`ChatResponseData.DraftPostDto`에 다음 필드를 둔다. `AiDraftPayload`에는 서버에서 발급하는 메타데이터를 추가하지 않는다.

| JSON 필드 | Java 타입 | 기존 글 수정 | 새 글 |
|---|---|---|---|
| `postId` | `Long` | `preview.originalPostId()` | `null` |
| `title` | `String` | 생성한 제목, 공백 제외 내용 필요, 최대 255자 | 동일 |
| `content` | `String` | 생성한 전체 Markdown 본문, 공백 제외 내용 필요 | 동일 |
| `requestId` | `UUID` | `preview.requestId()` | 응답 한 건당 서버에서 `UUID.randomUUID()` 한 번 |
| `basePostUpdatedAt` | `LocalDateTime` | `preview.basePostUpdatedAt()` | `null` |
| `postVersion` | `Long` | `preview.postVersion()`, 0 포함 | `null` |
| `categoryId` | `Long` | `preview.categoryId()` | `null` |
| `expiresAt` | `Instant` | `preview.expiresAt()` | `null` |

`basePostUpdatedAt`은 시간대가 없는 원문 시각이다. 소수점 이하 최대 6자리를 보존한다. `expiresAt`은 UTC의 절대 시각이며 JSON에서 `Z`로 끝난다. 만료 시각은 서버가 원문을 읽고 기록을 발급한 시각부터 30분 후다. 원문 수정 시각이나 모델 응답 완료 시각을 기준으로 계산하지 않는다.

## 3. 예외와 저장 경계

| 상황 | 채팅에서 처리할 일 |
|---|---|
| 미인증, 유효하지 않은 토큰, 만료 토큰 | 기존 보안 처리의 `401 AUTH_001/002/003` 유지 |
| 요청 검증 실패 | `400 COMMON_001` 유지 |
| `openEdit`이 `BusinessException`을 던지고 `getErrorCode() == PostErrorCode.NOT_FOUND` (`POST_002`) | 원문을 찾을 수 없다고 안내하고 `200`, `draft: null` |
| `openEdit`이 `BusinessException`을 던지고 `getErrorCode() == DraftErrorCode.DRAFT_INVALID_ORIGINAL_POST` (`DRAFT_005`) | 본인 글만 수정할 수 있다고 안내하고 `200`, `draft: null`. 타인 글의 본문은 모델에 전달하지 않는다. |
| 모델 호출 자체 실패 | 기존 `502 AI_001` 처리 유지. 데이터 접근 예외와 기타 비즈니스 예외는 기존 예외 처리기로 전파한다. |
| 모델 응답 시점에 이미 만료됨 | 생성 문구를 확인할 수 있게 `answer`에 보존하고 `draft: null`로 반환한다. 원문을 새로 확인하도록 안내한다. |

거부 사유는 요청 범위에 기록해 모델이 이후에 임의의 수정안을 만들어도 서버에서 거를 수 있게 한다. 실패한 조회를 모델 응답만으로 성공 처리하지 않는다.

프론트엔드는 독립적인 AI 수정안을 처음 저장할 때 `POST /api/drafts`에 다음 값을 보낸다. 채팅 응답의 `postId`가 저장 요청의 `originalPostId`가 된다. 카테고리와 텍스트는 사용자가 변경할 수 있다.

```json
{
  "requestId": "970ebec6-42a2-4167-b4fd-83e721d7d981",
  "originalPostId": 15,
  "basePostUpdatedAt": "2026-12-18T10:00:00.123456",
  "categoryId": 3,
  "title": "트랜잭션 입문",
  "content": "수정한 본문"
}
```

- 최초 저장 성공 시 조회 기록이 소비된다. 응답 유실 시 프론트엔드가 동일한 최초 요청을 재시도한다. 재생성 목적으로 채팅을 다시 호출하지 않는다.
- 유효한 기록으로 저장하면 생성 도중 원문이 바뀌었어도 예전 기준이 보존된다. 발행 시 변경은 `409 DRAFT_003`, 삭제는 `409 DRAFT_004`로 처리되고 초안은 남는다.
- 열려 있는 편집기만 만료 전에 기존 기록을 연장할 수 있다. 채팅 목록에서 자동 연장하지 않는다. 장시간 절전 후 만료된 기록은 복원하지 않는다. 만료·소비·불일치 시 `409 DRAFT_007`이며 서버가 최신 기준을 자동으로 덧붙이지 않는다.

## 4. AI 담당자 인수 조건

| 시나리오 | 확인할 결과 |
|---|---|
| 새 글, 참고 후 새 글, 요약 | 앞의 두 경우에만 서로 다른 UUID가 있는 새 글 형태가 오고 요약은 `draft: null` |
| 본인 글의 최초 버전이 0, 원문 시각이 마이크로초 정밀도 | 응답의 0과 원문 시각이 보존되고 응답을 매핑한 첫 저장이 `201 EDIT` |
| 한 요청에서 같은 도구 두 번, 같은 대화에서 다음 요청 한 번 | 요청 안에서는 한 건을 재사용하고 다음 요청에는 다른 UUID 발급 |
| 서로 다른 사용자·동시 요청·이전 대화의 글 번호·임의 번호 | 타 요청 기록을 사용할 수 없고 잘못된 대상은 `draft: null` |
| 타인 글, 없는 글, 대상 누락 | 설명만 반환하고 모델이나 응답에 잘못된 수정 대상이 전달되지 않음 |
| 생성 도중 다른 탭이 수정 | 처음 읽은 시각과 버전을 그대로 반환하고 기존 글을 덮어쓰지 않음 |
| 도구 결과 없이 편집기에서 제공한 본문만 다듬기 | 텍스트만 적용할 수 있는 새 글 형태이며 새 원문 기록이 없음 |
| 채팅만 완료 | `drafts`와 `posts`에는 쓰기가 없고 미사용 조회 기록은 만료됨 |
