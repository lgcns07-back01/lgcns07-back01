// 성공 응답: data만 담겨 와요
export type ApiResponse<T> = {
  data: T;
};

// 실패 응답: 에러 코드와 메시지 (입력 검증 실패면 errors에 칸별 오류)
export type ApiErrorResponse = {
  code: string;
  message: string;
  errors?: Record<string, string>;
};

// 페이징 응답: 목록 API의 data 모양
export type PageResponse<T> = {
  content: T[];          // 이번 페이지 목록
  page: number;          // 지금 페이지 (0부터)
  size: number;          // 한 페이지 개수
  totalElements: number; // 전체 글 수
  totalPages: number;    // 전체 페이지 수
  first: boolean;        // 첫 페이지인가?
  last: boolean;         // 마지막 페이지인가?
};