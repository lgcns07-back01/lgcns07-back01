export type PostSummary = {
  id: number;
  title: string;
  categoryName: string;
  nickname: string;
  createdAt: string;
};

export type PostDetail = {
  id: number;
  categoryId: number;
  categoryName: string;
  title: string;
  content: string;
  nickname: string;
  createdAt: string;
  updatedAt: string;
};