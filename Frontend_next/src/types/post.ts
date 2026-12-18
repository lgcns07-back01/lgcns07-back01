// 게시글 관련 타입 (노션 API 명세 기준)

// 작성자 (게시글, 댓글에서 같이 써요)
export type Author = {
  id: number;
  nickname: string;
};

// 카테고리
export type Category = {
  id: number;
  name: string;
};

// 댓글 하나
export type PostComment = {
  id: number;
  content: string;
  author: Author;
  createdAt: string;
  updatedAt: string;
};

// 게시글 목록의 카드 하나 (GET /api/posts → content 안의 한 칸)
export type PostSummary = {
  id: number;
  title: string;
  author: Author;
  category: Category;
  commentCount: number;
  createdAt: string;
  updatedAt: string;
};

// 게시글 상세 (GET /api/posts/{postId})
export type PostDetail = {
  id: number;
  title: string;
  content: string;
  author: Author;
  category: Category;
  commentCount: number;
  comments: PostComment[];
  version: number;
  createdAt: string;
  updatedAt: string;
};

// 게시글 작성·수정 때 보내는 것 (POST, PUT 요청 body)
export type PostRequest = {
  categoryId: number;
  title: string;
  content: string;
};

export type PostUpdateRequest = PostRequest & { version: number };

// 게시글 작성·수정 후 받는 것 (응답 data)
export type PostIdResponse = {
  id: number;
};
