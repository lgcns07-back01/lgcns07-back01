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

// 페이징 응답: 목록 API의 data 모양 (Spring Page)
export type PageResponse<T> = {
  content: T[];
  totalPages: number;
  number: number;
};