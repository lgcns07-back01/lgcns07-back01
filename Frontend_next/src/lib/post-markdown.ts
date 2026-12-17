import { remark } from "remark";
import remarkGfm from "remark-gfm";

type MarkdownNode = { type: string; url?: string; children?: MarkdownNode[] };

// Markdown AST로 검사하므로 코드 블록에 작성한 HTML 예제는 허용합니다.
export function validatePostMarkdown(markdown: string): string | null {
  const tree = remark().use(remarkGfm).parse(markdown) as MarkdownNode;
  function inspect(node: MarkdownNode): string | null {
    if (node.type === "html" || node.type.startsWith("mdx")) {
      return "본문에 HTML 태그를 직접 사용할 수 없습니다.";
    }
    if (typeof node.url === "string") {
      try {
        const url = new URL(node.url, "https://example.invalid");
        const protocols = node.type === "image" ? ["https:", "http:"] : ["https:", "http:", "mailto:"];
        if (!protocols.includes(url.protocol)) {
          return node.type === "image"
            ? "이미지는 HTTP 또는 HTTPS 주소로 추가해 주세요."
            : "지원하지 않는 링크 주소가 포함되어 있습니다.";
        }
      } catch {
        return "올바르지 않은 링크 주소가 포함되어 있습니다.";
      }
    }
    for (const child of node.children ?? []) {
      const error = inspect(child);
      if (error) return error;
    }
    return null;
  }
  return inspect(tree);
}
