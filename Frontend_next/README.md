# Spring AI 기술 블로그 - Frontend

Spring 공식 문서를 기반으로 AI 기술 질의응답 및 게시글 작성·공유 기능을 제공하는 기술 블로그입니다.

## 1. 설치 및 실행

프론트엔드 디렉터리로 이동합니다.

```bash
cd Frontend_next
```

필요한 라이브러리를 설치합니다.

```bash
npm install
```

개발 서버를 실행합니다.

```bash
npm run dev
```

브라우저에서 http://localhost:3000 에 접속합니다.

## 2. 환경변수 설정

`Frontend_next` 디렉터리에 `.env.local` 파일을 생성하고 백엔드 서버 주소를 설정합니다.

```env
NEXT_PUBLIC_API_BASE_URL=http://localhost:8080
NEXT_PUBLIC_AUTH_API_URL=http://localhost:8080
```

외부 백엔드 서버를 사용하는 경우 해당 서버 주소로 변경합니다.

## 3. 주요 기능

- 회원가입 및 로그인
- 게시글 조회, 작성, 수정 및 삭제
- 게시글 검색 및 카테고리 필터링
- 댓글 관리
- 내 게시글 조회
- Spring 공식 문서 기반 AI 질의응답
- AI 기반 게시글 작성, 요약 및 개선

## 4. 실행 환경 구분

- 개발 및 테스트 환경: `npm run dev`
- 실제 운영 환경: `npm run build` 빌드 후 -> `npm run start`
 
