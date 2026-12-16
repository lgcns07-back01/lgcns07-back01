import type { PageResponse } from "@/types/api";
import type { Author, Category, PostComment, PostDetail, PostSummary } from "@/types/post";

// 백엔드 API가 나오기 전까지 쓰는 가짜 데이터 (노션 API 명세 모양)

// 가짜 카테고리
const categories = {
  framework: { id: 1, name: "Spring Framework" },
  boot: { id: 2, name: "Spring Boot" },
  security: { id: 3, name: "Spring Security" },
  jpa: { id: 4, name: "Spring Data JPA" },
} satisfies Record<string, Category>;

// 가짜 작성자
const authors = {
  beginner: { id: 1, nickname: "스프링초보" },
  pro: { id: 2, nickname: "백엔드고수" },
  ai: { id: 3, nickname: "AI러버" },
} satisfies Record<string, Author>;

// 가짜 댓글 (글 id → 댓글 목록)
const commentsByPostId: Record<number, PostComment[]> = {
  1: [
    {
      id: 1,
      content: "fetch join이랑 페이징 같이 쓸 때 주의할 점도 궁금해요!",
      author: authors.pro,
      createdAt: "2026-12-15T14:00:00",
      updatedAt: "2026-12-15T14:00:00",
    },
    {
      id: 2,
      content: "@BatchSize로 바꾸니까 쿼리 수가 확 줄었어요. 감사합니다.",
      author: authors.ai,
      createdAt: "2026-12-15T15:30:00",
      updatedAt: "2026-12-15T15:30:00",
    },
  ],
  2: [
    {
      id: 3,
      content: "Refresh Token은 어디에 저장하는 게 좋을까요?",
      author: authors.beginner,
      createdAt: "2026-12-14T20:00:00",
      updatedAt: "2026-12-14T20:00:00",
    },
  ],
};

// 글 목록 (댓글 수, 수정 시간은 아래에서 자동으로 채워요)
const rawPosts: Omit<PostSummary, "commentCount" | "updatedAt">[] = [
  {
    id: 1,
    title: "JPA N+1 문제와 해결 방법",
    category: categories.jpa,
    author: authors.beginner,
    createdAt: "2026-12-15T13:00:00",
  },
  {
    id: 2,
    title: "JWT 인증 흐름 한눈에 보기",
    category: categories.security,
    author: authors.pro,
    createdAt: "2026-12-14T18:20:00",
  },
  {
    id: 3,
    title: "Spring Boot 자동 설정은 어떻게 동작할까?",
    category: categories.boot,
    author: authors.beginner,
    createdAt: "2026-12-14T09:10:00",
  },
  {
    id: 4,
    title: "@Transactional을 붙였는데 롤백이 안 돼요",
    category: categories.framework,
    author: authors.ai,
    createdAt: "2026-12-13T21:45:00",
  },
  {
    id: 5,
    title: "Spring AI로 RAG 챗봇 만들기",
    category: categories.boot,
    author: authors.ai,
    createdAt: "2026-12-13T11:00:00",
  },
  {
    id: 6,
    title: "SecurityFilterChain 설정 기본기",
    category: categories.security,
    author: authors.pro,
    createdAt: "2026-12-12T15:30:00",
  },
  {
    id: 7,
    title: "Bean Validation으로 입력값 검증하기",
    category: categories.framework,
    author: authors.beginner,
    createdAt: "2026-12-12T10:00:00",
  },
  {
    id: 8,
    title: "@RestControllerAdvice로 예외 한 곳에서 처리하기",
    category: categories.framework,
    author: authors.pro,
    createdAt: "2026-12-11T17:40:00",
  },
  {
    id: 9,
    title: "Spring Data JPA 페이징 Pageable 사용법",
    category: categories.jpa,
    author: authors.ai,
    createdAt: "2026-12-11T09:20:00",
  },
  {
    id: 10,
    title: "application.properties와 프로필 나누기",
    category: categories.boot,
    author: authors.beginner,
    createdAt: "2026-12-10T20:15:00",
  },
  {
    id: 11,
    title: "비밀번호는 BCrypt로 저장하세요",
    category: categories.security,
    author: authors.pro,
    createdAt: "2026-12-10T13:30:00",
  },
  {
    id: 12,
    title: "CORS 오류가 나는 이유와 해결",
    category: categories.security,
    author: authors.ai,
    createdAt: "2026-12-09T16:45:00",
  },
];

const posts: PostSummary[] = rawPosts.map((post) => ({
  ...post,
  commentCount: commentsByPostId[post.id]?.length ?? 0,
  updatedAt: post.createdAt,
}));

// 목록 API 흉내: page번째 페이지의 글만 잘라서 돌려줘요 (page는 0부터)
export function getMockPostPage(page: number, size = 10): PageResponse<PostSummary> {
  const start = page * size;
  const totalPages = Math.ceil(posts.length / size);

  return {
    content: posts.slice(start, start + size),
    page,
    size,
    totalElements: posts.length,
    totalPages,
    first: page === 0,
    last: page >= totalPages - 1,
  };
}

// 1번 글 전용 테스트 본문: Markdown 모양 확인 + XSS 차단 확인용
const sampleMarkdown = [
  "## N+1 문제가 뭐예요?",
  "",
  "게시글 10개를 조회했는데 **작성자 조회 쿼리가 10번 더** 나가는 문제예요. `fetch join`으로 해결할 수 있어요.",
  "",
  "### 해결 코드",
  "",
  "```java",
  "@Query(\"select p from Post p join fetch p.user\")",
  "List<Post> findAllWithUser();",
  "```",
  "",
  "### 방법 비교",
  "",
  "| 방법 | 장점 | 단점 |",
  "| --- | --- | --- |",
  "| fetch join | 쿼리 1번 | 페이징과 같이 쓰기 어려움 |",
  "| @BatchSize | 페이징 가능 | 쿼리가 몇 번 더 나감 |",
  "",
  "> 팁: 개발할 때는 SQL 로그를 켜 두면 N+1을 빨리 찾을 수 있어요.",
  "",
  "1. 쿼리 로그 켜기",
  "2. N+1 찾기",
  "3. fetch join 적용",
  "",
  "자세한 내용은 [Spring Data JPA 공식 문서](https://docs.spring.io/spring-data/jpa/reference/)를 보세요.",
  "",
  "### XSS 테스트 (아래는 실행되면 안 돼요)",
  "",
  "<script>alert('xss')</script>",
  "",
  "<img src=x onerror=\"alert('xss')\">",
  "",
  "[위험한 링크](javascript:alert('xss'))",
].join("\n");

// 상세 API 흉내: id로 글 하나 찾기 (없으면 undefined)
export function getMockPostDetail(id: number): PostDetail | undefined {
  const post = posts.find((p) => p.id === id);
  if (!post) return undefined;

  return {
    ...post,
    content:
      id === 1
        ? sampleMarkdown
        : `## ${post.title}\n\n이 글은 **mock 데이터**예요.\n\n- 백엔드 API가 나오면 진짜 본문으로 바뀌어요.\n- 본문은 Markdown 원문이에요.`,
    comments: commentsByPostId[id] ?? [],
  };
}