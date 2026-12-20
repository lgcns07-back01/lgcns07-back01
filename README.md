# Spring AI 기술 블로그

Spring 공식 문서를 근거로 답하는 AI 챗봇과 함께 기술 글을 쓰고 관리하는 블로그입니다.

- **공식 문서 질의응답**: Spring Boot · Framework · Security · Data JPA 문서에서 근거를 찾아 답하고 출처를 표시합니다. 문서에 없는 내용은 확인할 수 없다고 답합니다.
- **AI 글쓰기**: 대화로 새 글과 수정안의 초안을 만들고, 글쓰기 화면에서 편집 중인 글을 바로 고칩니다. 저장은 사용자가 확인한 뒤에만 합니다.
- **블로그**: 게시글 검색·카테고리·페이징, 댓글, 임시저장과 이어쓰기, 관리자 카테고리 설정을 제공합니다.

## 기술 스택

| 구분 | 기술 |
|------|------|
| Frontend | Next.js 16.5.1, React 19.3.1, TypeScript, Tailwind CSS 4 |
| Backend | Java 17, Spring Boot 4.0.10, Spring Security(JWT), Spring Data JPA |
| AI | Spring AI 2.0.3, OpenAI `gpt-4o-mini` · `text-embedding-3-small` |
| Database | MariaDB 11(업무 데이터), PostgreSQL 16 + pgvector(문서 임베딩) |

```
[사용자 (Browser)]
        │ HTTP (Port: 3000)
        ▼
[Frontend (Next.js)]
        │ REST API / JWT (Port: 8080) - 브라우저에서 직접 호출
        ▼
[Backend: Spring Boot + Spring AI] ──────▶ [OpenAI API (HTTPS / 443)]
        │                     │             (gpt-4o-mini / text-embedding-3-small)
        │ JPA (Port: 3306)    │ VectorStore (Port: 5432)
        ▼                     ▼
    [MariaDB]           [PostgreSQL + pgvector]
```

Spring AI는 별도 서버가 아니라 Backend 안에서 동작합니다.

## 실행 방법

### 준비물

- JDK 17
- Node.js 20.9 이상
- Docker (Docker Compose 포함)
- OpenAI API Key

`3000`(Frontend), `8080`(Backend), `3306`(MariaDB), `5432`(PostgreSQL) 포트를 사용합니다. 로컬 MariaDB나 PostgreSQL이 같은 포트를 쓰고 있으면 먼저 중지합니다.

아래 명령은 따로 적지 않으면 프로젝트 루트에서 실행합니다.

### 1. 환경변수 설정

```bash
cp .env.example .env        # Windows PowerShell: Copy-Item .env.example .env
```

`.env`를 열어 값을 채웁니다.

| 변수 | 설명 |
|------|------|
| `DB_USERNAME`, `DB_PASSWORD` | MariaDB 앱 계정. 새로 정해서 입력 |
| `DB_ROOT_PASSWORD` | MariaDB root 비밀번호. 새로 정해서 입력 |
| `VECTOR_DB_USERNAME`, `VECTOR_DB_PASSWORD` | PostgreSQL 계정. 새로 정해서 입력 |
| `CORS_ALLOWED_ORIGINS` | 허용할 Frontend 주소. 로컬에서는 `http://localhost:3000` |
| `JWT_SECRET` | JWT 서명 키. 32바이트 이상의 임의 문자열 (예: `openssl rand -hex 32`로 생성) |
| `OPENAI_API_KEY` | OpenAI API Key |

`.env`는 Git에 올리지 않습니다.

### 2. 데이터베이스 실행

```bash
docker compose up -d
```

테이블은 Backend가 시작할 때 자동으로 만듭니다.

### 3. 공식 문서 적재와 Backend 실행

처음 한 번은 문서 적재 옵션을 붙여 실행합니다. Spring 공식 문서 19개를 임베딩해 저장하며 OpenAI 비용이 발생합니다.

```bash
# macOS / Linux
sh mvnw spring-boot:run "-Dspring-boot.run.arguments=--demo=ingest"

# Windows
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--demo=ingest"
```

적재가 끝나도 서버는 계속 실행됩니다. 다음부터는 옵션 없이 실행합니다.

```bash
sh mvnw spring-boot:run     # Windows: .\mvnw.cmd spring-boot:run
```

카테고리가 하나도 없으면 기본 카테고리를 자동으로 등록합니다.

### 4. Frontend 실행

새 터미널에서 `Frontend_next/.env.local` 파일을 만들고 Backend 주소를 입력합니다.

```env
NEXT_PUBLIC_API_BASE_URL=http://localhost:8080
NEXT_PUBLIC_AUTH_API_URL=http://localhost:8080
```

```bash
cd Frontend_next
npm install
npm run dev
```

브라우저에서 `http://localhost:3000`에 접속합니다.

### 5. 동작 확인

회원가입과 로그인을 한 뒤 챗봇에 아래와 같이 물어봅니다.

| 질문 | 기대 결과 |
|------|-----------|
| Spring Security의 인증 과정을 설명해 줘 | 공식 문서를 근거로 답하고 출처 표시 (RAG) |
| 내가 쓴 글 목록 보여줘 | 로그인한 사용자의 글 조회 (Tool) |
| Kafka 컨슈머는 어떻게 만들어? | 문서에서 확인할 수 없다고 답변 |

### 관리자 계정

관리자는 카테고리를 추가하고 삭제할 수 있습니다. 회원가입한 계정의 역할을 DB에서 바꾼 뒤 화면을 새로고침합니다.

```bash
docker compose exec mariadb mariadb -u root -p appdb
```

```sql
UPDATE users SET role = 'ADMIN' WHERE email = '관리자 이메일';
```

## 테스트

```bash
sh mvnw test                # Windows: .\mvnw.cmd test
```

통합 테스트가 DB를 사용하므로 `.env`를 채우고 두 데이터베이스를 먼저 실행해야 합니다.

RAG 품질은 정해 둔 20문항으로 평가합니다. 한국어 질문을 영어 검색어로 바꾼 뒤 통과율이 55%에서 95%로 올랐습니다. (평가 결과: `docs/eval/rag-eval-report-2026-12-18.md`) 다시 평가하려면 `--demo=ingest` 대신 `--demo=eval`로 실행합니다. OpenAI 비용이 발생합니다.

## 프로젝트 구조

```text
├── src/main/java/com/inspirecamp7/techblog/
│   ├── domain/          # 인증, 회원, 카테고리, 게시글, 댓글, 임시저장
│   ├── ai/              # 챗봇, 문서 적재·검색, 게시글 조회 Tool, RAG 평가
│   └── global/          # 보안, 예외 처리, 공통 응답, DataSource 설정
├── src/main/resources/  # 설정, 프롬프트, 평가 문항
├── src/test/            # 테스트
├── Frontend_next/       # Next.js 프론트엔드
├── docs/
│   ├── Artifacts/       # 개발 산출물
│   ├── eval/            # RAG 평가 결과
│   └── spring/          # 챗봇이 근거로 쓰는 Spring 공식 문서
├── docker-compose.yaml  # MariaDB, PostgreSQL(pgvector)
└── .env.example         # 환경변수 목록
```

## 개발 산출물

`docs/Artifacts/` 폴더에 있습니다.

1. 프로젝트 계획서
2. 시스템 아키텍처 설계서
3. 데이터베이스 설계서
4. API 설계서
5. Backend 개발 명세서
6. Frontend 개발 명세서
7. AI 모듈 연동 명세서

## 팀원

| 이름 | 역할 | 담당 |
|------|------|------|
| 박주훈 | Frontend | 공통 화면, 로그인, 챗봇, 글쓰기·임시저장 화면 |
| 최동하 | Frontend | 게시글 목록·상세, 댓글 화면 |
| 방경호 | Backend | 로그인, 게시글 |
| 박정호 | Backend | 인증·인가, 회원, 카테고리, 임시저장, 공통 기반 |
| 이지혜 | Backend | 댓글, API 명세 |
| 강다영 | AI | 챗봇, 대화 기억, 게시글 조회 Tool, AI 초안 |
| 송기찬 | AI | 문서 적재·검색, RAG 평가 |

## 라이선스

`docs/spring/`의 Spring 공식 문서는 Apache License 2.0을 따릅니다. 원본 주소와 버전은 `docs/spring/README.md`에 있습니다.
