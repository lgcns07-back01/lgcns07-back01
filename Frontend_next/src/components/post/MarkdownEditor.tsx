"use client";

import { useEffect, useRef, useState, type RefObject } from "react";
import type { Crepe } from "@milkdown/crepe";
import "@milkdown/crepe/theme/common/style.css";
import "@milkdown/crepe/theme/frame.css";
import styles from "./post-form.module.css";

type Props = {
  initialValue: string;
  onChange: (value: string) => void;
  onReady: (ready: boolean) => void;
  editorRef: RefObject<Crepe | null>;
  disabled: boolean;
};

export default function MarkdownEditor({ initialValue, onChange, onReady, editorRef, disabled }: Props) {
  const hostRef = useRef<HTMLDivElement>(null);
  const [status, setStatus] = useState<"loading" | "ready" | "error">("loading");
  const [retry, setRetry] = useState(0);

  useEffect(() => {
    const host = hostRef.current;
    if (!host) return;
    // 각 effect에 독립적인 DOM을 할당하여 Strict Mode 재마운트 시 경합을 방지합니다.
    const root = document.createElement("div");
    host.appendChild(root);
    let cancelled = false;
    let created = false;
    let instance: Crepe | null = null;

    onReady(false);
    setStatus("loading");
    async function initialize() {
      try {
        const { Crepe } = await import("@milkdown/crepe");
        if (cancelled) return;
        instance = new Crepe({
          root,
          defaultValue: initialValue,
          preserveSource: true,
          features: {
            [Crepe.Feature.TopBar]: true,
            [Crepe.Feature.Toolbar]: true,
            [Crepe.Feature.AI]: false,
          },
          featureConfigs: {
            [Crepe.Feature.Placeholder]: { text: "본문을 작성해 주세요." },
            [Crepe.Feature.ImageBlock]: {
              inlineUploadPlaceholderText: "이미지 URL 붙여넣기",
              blockUploadPlaceholderText: "이미지 URL 붙여넣기",
            },
          },
        });
        instance.on(listener => {
          listener.markdownUpdated((_ctx, markdown) => {
            if (!cancelled) onChange(markdown);
          });
        });
        await instance.create();
        created = true;
        if (cancelled) {
          await instance.destroy();
          return;
        }
        editorRef.current = instance;
        const editable = root.querySelector<HTMLElement>(".ProseMirror");
        editable?.setAttribute("aria-label", "게시글 본문");
        editable?.setAttribute("aria-multiline", "true");
        setStatus("ready");
        onReady(true);
      } catch {
        if (instance) {
          try { await instance.destroy(); } catch { /* 초기화 실패 후 정리 */ }
        }
        if (!cancelled) {
          setStatus("error");
          onReady(false);
        }
      }
    }
    void initialize();
    return () => {
      cancelled = true;
      if (editorRef.current === instance) editorRef.current = null;
      root.remove();
      if (created && instance) void instance.destroy().catch(() => {});
    };
  }, [initialValue, onChange, onReady, editorRef, retry]);

  useEffect(() => {
    editorRef.current?.setReadonly(disabled);
  }, [editorRef, disabled, status]);

  return (
    <div className={styles.editorShell}>
      {status === "loading" && <p className={styles.editorStatus} role="status">편집기를 불러오는 중입니다.</p>}
      {status === "error" && <p className={styles.editorStatus} role="alert">편집기를 불러오지 못했습니다. <button type="button" className={styles.retry} onClick={() => setRetry(n => n + 1)}>다시 시도</button></p>}
      <div id="post-content" ref={hostRef} className={styles.editor} />
    </div>
  );
}
