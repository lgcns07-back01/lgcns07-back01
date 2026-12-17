import { formatDate } from "@/lib/format";
import type { PostComment } from "@/types/post";

// 게시글 상세 아래의 댓글 목록
export default function CommentList({ comments }: { comments: PostComment[] }) {
  return (
    <section className="mt-8" aria-labelledby="comment-title">
      <h2 id="comment-title" className="text-lg font-bold text-gray-900">
        댓글 <span className="text-emerald-600">{comments.length}</span>
      </h2>

      {comments.length === 0 ? (
        <p className="mt-4 rounded-xl border border-dashed border-gray-200 py-8 text-center text-sm text-gray-500">
          아직 댓글이 없어요. 첫 댓글을 남겨 보세요.
        </p>
      ) : (
        <ul className="mt-4 flex flex-col gap-3">
          {comments.map((comment) => (
            <li
              key={comment.id}
              className="rounded-xl border border-gray-200 bg-white px-5 py-4 shadow-sm"
            >
              {/* 윗줄: 작성자 · 날짜 */}
              <p className="text-sm text-gray-500">
                <span className="font-medium text-gray-700">
                  {comment.author.nickname}
                </span>
                {" · "}
                {formatDate(comment.createdAt)}
              </p>

              {/* 댓글 내용: 줄바꿈은 그대로 보여주기 */}
              <p className="mt-2 whitespace-pre-wrap break-words text-gray-800">
                {comment.content}
              </p>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
