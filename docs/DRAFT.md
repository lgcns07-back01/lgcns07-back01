# Draft 서버 인수인계

2026-12-17 · `feature/draft`

[DraftService](../src/main/java/com/inspirecamp7/techblog/domain/draft/service/DraftService.java)의 여섯 경로를 구현했다. 수정안의 원문 읽기와 UUID 발급은 [DraftPreviewService.openEdit](../src/main/java/com/inspirecamp7/techblog/domain/draft/service/DraftPreviewService.java)에서 담당한다. Spring 빈을 직접 호출할 수 있어 AI 응답 없이 저장부터 발행까지 검증할 수 있다.

**채팅 화면에서 수정안을 저장하려면 아직 AI 연동이 필요하다.** [AI 담당자 요청서](DRAFT_AI.md)에 도구 호출, 요청별 보관, 응답 필드, 재시도 예시를 정리했다. 미리보기 기록을 외부에서 직접 생성하는 HTTP 경로는 없다.

## API 동작

모든 경로는 인증이 필요하다. 타인 소유의 초안과 없는 초안은 모두 `404 DRAFT_001`이다.

| 요청 | 동작 |
|---|---|
| `POST /api/drafts` | `201`과 초안 ID, 종류, 버전, 수정 시각을 반환한다. 제목과 본문 중 하나 이상이 필요하다. 같은 사용자와 UUID로 저장한 초안이 남아 있으면 기존 값을 반환한다. |
| `GET /api/drafts?page=0&size=10` | 본인의 초안만 수정 시각과 ID 내림차순으로 조회한다. 본문은 조회하지 않는다. 크기는 1~100이며 빈 제목은 목록에서만 ‘제목 없음’으로 표시한다. |
| `GET /api/drafts/{id}` | 편집할 원래 제목, 본문, 카테고리, 원문 연결과 기준 시각, 버전을 반환한다. |
| `PUT /api/drafts/{id}` | 제목, 본문, 카테고리와 읽었던 버전을 보낸다. 원문과 기준 시각은 유지한다. 응답의 버전을 다음 변경에 사용한다. |
| `DELETE /api/drafts/{id}?version=0` | 본인의 해당 버전 초안만 삭제하고 `204`를 반환한다. |
| `POST /api/drafts/{id}/publish` | 본문에 `{"version":0}`을 보낸다. 발행된 글의 `data.postId`로 이동한다. 다시 발행하면 삭제된 초안이므로 `404`가 된다. |

최초 요청의 중복 확인은 초안이 존재하는 동안만 가능하다. 발행·삭제 후 이전 생성 요청을 재전송하지 않는다. 저장된 초안은 30분 만료 대상에서 제외한다.

## 동시 요청과 실패 처리

- 새 글 저장 시 `uk_drafts_user_request` 충돌은 쓰기 트랜잭션 롤백 후 별도 트랜잭션에서 재조회한다. 다른 무결성 오류는 전파한다.
- 수정안 저장은 사용자와 UUID로 미리보기 행을 잠근 뒤 기존 초안을 찾는다. 최초 저장일 때만 소유권, 원문 ID, 기준 시각, 만료 여부를 검사한다. 미리보기 삭제와 초안 저장은 함께 커밋한다. 유효하지 않은 기록은 `409 DRAFT_007`이다.
- 재저장·삭제의 버전 불일치와 쓰기 시 낙관적 잠금 충돌은 `409 DRAFT_002`다. 편집 내용을 보존하고 최신 초안을 확인한다.
- 발행은 초안에 쓰기 잠금을 걸고 저장된 데이터에 `PostRequest` 검증을 적용한다. 필수값이 부족하면 `400 DRAFT_006`이다. 수정안은 원문에도 쓰기 잠금을 걸고 작성자와 기준 시각을 대조한다. 원문 변경은 `409 DRAFT_003`, 삭제는 `409 DRAFT_004`다. 게시글 등록·수정과 해당 초안 삭제가 함께 롤백된다.

## MariaDB와 테스트

신규 스키마에서는 Hibernate가 `draft_edit_previews`와 만료 시각 인덱스를 만들고, `drafts.original_post_id`와 `drafts.category_id`의 외래 키에 `ON DELETE SET NULL`을 적용한다. 기존 스키마의 삭제 규칙은 `ddl-auto=update`만으로 바뀌지 않을 수 있다. [확인용 SQL](sql/draft-foreign-keys.sql)은 현재 규칙과 변경이 필요한 경우의 SQL을 출력한다. 적용 전후 두 행과 `SHOW CREATE TABLE drafts`의 유일 제약을 확인한다.

2026-12-17 Maven Surefire 보고서에서 **Draft 단위 테스트 47건이 모두 통과**한 것을 확인했다. 실패·오류·건너뜀은 각각 0건이다. 매개변수별 실행을 포함해 생성과 중복 복구 17건, 미리보기 4건, 초안 관리 17건, 발행 조건 9건이다.

2026-12-17 개발자가 현재 사용 중인 MariaDB에서 `DraftIntegrationTest`가 통과했다고 보고했다. 이 테스트는 동시 저장·발행, 롤백, 원문과 카테고리 삭제 후 초안 보존을 다룬다. 로컬 Surefire 보고서에는 단위 테스트 결과만 있어 통합 테스트 실행 건수는 별도로 집계하지 않았다.

단위 테스트는 프로젝트 루트의 PowerShell에서 실행한다.

```powershell
.\mvnw.cmd "-Dtest=DraftCreationTransactionsTest,DraftPreviewServiceTest,DraftServiceTest,DraftPublishHelperTest" test
```

[통합 테스트](../src/test/java/com/inspirecamp7/techblog/domain/draft/service/DraftIntegrationTest.java)는 JPA와 필요한 Spring 빈만 로드한다. OpenAI 호출과 벡터 DB 연결은 필요 없다. 서비스별 트랜잭션을 실제 커밋하고 테스트가 만든 데이터를 정리한다. 아래는 별도 테스트 DB인 `appdb_test`에서 실행하는 예시다.

```powershell
.\mvnw.cmd "-Dspring.datasource.url=jdbc:mariadb://localhost:3306/appdb_test" "-Dtest=DraftIntegrationTest" test
```

## 복구 지점

| 커밋 | 포함된 변경 |
|---|---|
| `1466872` | AI 담당자 요청서 |
| `bc86ed8` | 수정용 원문 미리보기 발급, 만료 정리 |
| `d175b05` | 수정안 검증, 저장과 미리보기 소비 |
| `69cfe39` | 목록·상세 조회 |
| `151d542` | 버전 기반 재저장·삭제 |
| `3aeecf0` | 잠금과 원문 충돌 검사를 포함한 발행 |
| `4ff11a0` | 원문·카테고리 삭제 시 초안 보존 |
| `95a8958` | MariaDB 통합 테스트 |
| `7c96b13` | 초안 생성 분기와 트랜잭션 분리 |

특정 시점의 코드를 별도 작업 디렉터리에서 보려면 예를 들어 `git worktree add --detach ../tech-blog-draft-check 7c96b13`을 사용한다. Git 복구는 DB 스키마와 이미 저장된 데이터를 변경하지 않는다.
