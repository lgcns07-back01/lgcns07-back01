import type { PageResponse } from "@/types/api";
import type { PostDetail, PostSummary } from "@/types/post";

// 백엔드 API가 나오기 전까지 쓰는 가짜 데이터 (GET /api/posts 응답 모양)
const posts: PostSummary[] = [
  {
    id: 1,
    title: "JPA N+1 문제와 해결 방법",
    categoryName: "Spring Data JPA",
    nickname: "스프링초보",
    createdAt: "2026-12-15T13:00:00",
  },
  {
    id: 2,
    title: "JWT 인증 흐름 한눈에 보기",
    categoryName: "Spring Security",
    nickname: "백엔드고수",
    createdAt: "2026-12-14T18:20:00",
  },
  {
    id: 3,
    title: "Spring Boot 자동 설정은 어떻게 동작할까?",
    categoryName: "Spring Boot",
    nickname: "스프링초보",
    createdAt: "2026-12-14T09:10:00",
  },
  {
    id: 4,
    title: "@Transactional을 붙였는데 롤백이 안 돼요",
    categoryName: "Spring Framework",
    nickname: "AI러버",
    createdAt: "2026-12-13T21:45:00",
  },
  {
    id: 5,
    title: "Spring AI로 RAG 챗봇 만들기",
    categoryName: "Spring Boot",
    nickname: "AI러버",
    createdAt: "2026-12-13T11:00:00",
  },
  {
    id: 6,
    title: "SecurityFilterChain 설정 기본기",
    categoryName: "Spring Security",
    nickname: "백엔드고수",
    createdAt: "2026-12-12T15:30:00",
  },
  {
    id: 7,
    title: "Bean Validation으로 입력값 검증하기",
    categoryName: "Spring Framework",
    nickname: "스프링초보",
    createdAt: "2026-12-12T10:00:00",
  },
  {
    id: 8,
    title: "@RestControllerAdvice로 예외 한 곳에서 처리하기",
    categoryName: "Spring Framework",
    nickname: "백엔드고수",
    createdAt: "2026-12-11T17:40:00",
  },
  {
    id: 9,
    title: "Spring Data JPA 페이징 Pageable 사용법",
    categoryName: "Spring Data JPA",
    nickname: "AI러버",
    createdAt: "2026-12-11T09:20:00",
  },
  {
    id: 10,
    title: "application.properties와 프로필 나누기",
    categoryName: "Spring Boot",
    nickname: "스프링초보",
    createdAt: "2026-12-10T20:15:00",
  },
  {
    id: 11,
    title: "비밀번호는 BCrypt로 저장하세요",
    categoryName: "Spring Security",
    nickname: "백엔드고수",
    createdAt: "2026-12-10T13:30:00",
  },
  {
    id: 12,
    title: "CORS 오류가 나는 이유와 해결",
    categoryName: "Spring Security",
    nickname: "AI러버",
    createdAt: "2026-12-09T16:45:00",
  },
];

// 목록 API 흉내: page번째 페이지의 글만 잘라서 돌려줘요 (page는 0부터)
export function getMockPostPage(page: number, size = 3): PageResponse<PostSummary> {
  const start = page * size;

  return {
    content: posts.slice(start, start + size),
    totalPages: Math.ceil(posts.length / size),
    number: page,
  };
}


// 상세 API 흉내: id로 글 하나 찾기 (없으면 undefined)
export function getMockPostDetail(id: number): PostDetail | undefined {
  const post = posts.find((p) => p.id === id);
  if (!post) return undefined;

  return {
    ...post,
    categoryId: 1, // 가짜 값
    content: `## ${post.title}\n\n이 글은 **mock 데이터**예요.\n\n- 백엔드 API가 나오면 진짜 본문으로 바뀌어요.\n- 본문은 Markdown 원문이에요.`,
    updatedAt: post.createdAt,
  };
}