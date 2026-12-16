export type ApiResponse<T> = {
  success: boolean;
  code: string;
  message: string;
  data: T | null;
};

export type PageResponse<T> = {
  content: T[];
  totalPages: number;
  number: number;
};