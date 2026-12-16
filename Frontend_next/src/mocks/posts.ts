import type { PageResponse } from "@/types/api";
import type { PostSummary } from "@/types/post";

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
];

// 목록 API가 주는 data 모양 그대로 (1페이지 = page 0)
export const mockPostPage: PageResponse<PostSummary> = {
  content: posts,
  totalPages: 1,
  number: 0,
};