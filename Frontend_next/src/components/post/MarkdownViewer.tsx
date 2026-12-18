import Markdown from "react-markdown";
import remarkGfm from "remark-gfm";
import { remarkEditorEmptyLines } from "@/lib/post-markdown";

// 게시글 본문(Markdown)을 읽기 좋은 화면으로 그려 주는 컴포넌트
// 본문 속 HTML 태그(<script> 등)는 실행하지 않고 무시해요 (XSS 방지)
// 에디터가 빈 줄 대신 넣는 <br />만 실제 빈 줄로 그려요
export default function MarkdownViewer({ content }: { content: string }) {
  return (
    <div className="leading-relaxed text-gray-800 [&>:first-child]:mt-0">
      <Markdown
        remarkPlugins={[remarkGfm, remarkEditorEmptyLines]}
        components={{
          h1: ({ children }) => <h1 className="mt-8 mb-4 text-2xl font-bold text-gray-900">{children}</h1>,
          h2: ({ children }) => <h2 className="mt-8 mb-3 text-xl font-bold text-gray-900">{children}</h2>,
          h3: ({ children }) => <h3 className="mt-6 mb-2 text-lg font-bold text-gray-900">{children}</h3>,
          p: ({ children }) => <p className="my-4">{children}</p>,
          ul: ({ children }) => <ul className="my-4 list-disc pl-6">{children}</ul>,
          ol: ({ children }) => <ol className="my-4 list-decimal pl-6">{children}</ol>,
          li: ({ children }) => <li className="my-1">{children}</li>,
          a: ({ href, children }) => (
            <a href={href} target="_blank" rel="noopener noreferrer" className="text-emerald-700 underline hover:text-emerald-800">
              {children}
            </a>
          ),
          blockquote: ({ children }) => (
            <blockquote className="my-4 border-l-4 border-emerald-200 pl-4 text-gray-600">{children}</blockquote>
          ),
          code: ({ children }) => (
            <code className="rounded bg-gray-100 px-1.5 py-0.5 font-mono text-sm text-emerald-800">{children}</code>
          ),
          pre: ({ children }) => (
            <pre className="my-4 overflow-x-auto rounded-lg bg-gray-900 p-4 text-sm text-gray-100 [&_code]:bg-transparent [&_code]:p-0 [&_code]:text-gray-100">
              {children}
            </pre>
          ),
          table: ({ children }) => <table className="my-4 w-full border-collapse text-sm">{children}</table>,
          th: ({ children }) => <th className="border border-gray-200 bg-gray-50 px-3 py-2 text-left">{children}</th>,
          td: ({ children }) => <td className="border border-gray-200 px-3 py-2">{children}</td>,
        }}
      >
        {content}
      </Markdown>
    </div>
  );
}
