"use client";

import Link from "next/link";
import { ArrowLeft, Check, ChevronDown } from "lucide-react";
import { useRouter } from "next/navigation";
import { useEffect, useRef, useState, type FormEvent } from "react";
import type { Crepe } from "@milkdown/crepe";
import { useAuth } from "@/components/auth-context";
import { apiRequest, type ChatDraft } from "@/lib/chat";
import { validatePostMarkdown } from "@/lib/post-markdown";
import type { Category, PostIdResponse, PostRequest } from "@/types/post";
import MarkdownEditor from "./MarkdownEditor";
import styles from "./post-form.module.css";

type Props = {
  postId?: number | null;
  initialValues?: PostRequest;
};

export default function PostForm({ postId = null, initialValues }: Props) {
  const { user, loadingUser } = useAuth();
  if (loadingUser) return <main className={styles.page}><p role="status">회원 정보를 확인하는 중입니다.</p></main>;
  if (!user && !(process.env.NODE_ENV === "development" && postId === null)) return <main className={styles.page}><h1>게시글 작성</h1><p className={styles.signIn}>로그인 후 게시글을 작성할 수 있습니다.</p><Link className={styles.back} href="/">홈으로 이동</Link></main>;
  return <PostFormContent key={`${user?.id ?? 0}:${postId}`} userId={user?.id ?? 0} postId={postId} initialValues={initialValues} />;
}

function PostFormContent({ userId, postId = null, initialValues }: Props & { userId: number }) {
  const router = useRouter();
  const [title, setTitle] = useState(initialValues?.title ?? "");
  const [categoryId, setCategoryId] = useState<number | "">(initialValues?.categoryId ?? "");
  const [initialContent, setInitialContent] = useState(initialValues?.content ?? "");
  const [content, setContent] = useState(initialValues?.content ?? "");
  const [draftReady, setDraftReady] = useState(false);
  const [draftApplied, setDraftApplied] = useState(false);
  const [categories, setCategories] = useState<Category[]>([]);
  const [categoryStatus, setCategoryStatus] = useState<"loading" | "ready" | "error">("loading");
  const [retry, setRetry] = useState(0);
  const [editorReady, setEditorReady] = useState(false);
  const [saving, setSaving] = useState(false);
  const [notice, setNotice] = useState("");
  const editorRef = useRef<Crepe | null>(null);
  const savingRef = useRef(false);
  const draftRead = useRef(false);

  useEffect(() => {
    if (draftRead.current) return;
    draftRead.current = true;
    try {
      const raw = sessionStorage.getItem("aiDraft");
      if (raw) {
        const draft = JSON.parse(raw) as ChatDraft;
        if (draft.postId === postId && typeof draft.title === "string" && typeof draft.content === "string") {
          const error = validatePostMarkdown(draft.content);
          if (error) {
            setNotice(error);
          } else {
            setTitle(draft.title);
            setInitialContent(draft.content);
            setContent(draft.content);
            setDraftApplied(true);
            sessionStorage.removeItem("aiDraft");
          }
        }
      }
    } catch {
      setNotice("초안을 불러오지 못했습니다.");
    } finally {
      setDraftReady(true);
    }
  }, [postId]);

  useEffect(() => {
    const controller = new AbortController();
    const base = process.env.NEXT_PUBLIC_API_BASE_URL || process.env.NEXT_PUBLIC_AUTH_API_URL;
    setCategoryStatus("loading");
    async function loadCategories() {
      try {
        const token = sessionStorage.getItem("accessToken");
        if (!base || !token) throw new Error();
        const response = await fetch(`${base.replace(/\/$/, "")}/api/categories`, {
          headers: { Authorization: `Bearer ${token}` },
          signal: controller.signal,
          cache: "no-store",
        });
        if (!response.ok) throw new Error();
        const result = await response.json();
        const list = Array.isArray(result?.data) ? result.data : result?.data?.content;
        if (!Array.isArray(list) || !list.every((item: unknown) =>
          typeof item === "object" && item !== null &&
          "id" in item && typeof item.id === "number" && Number.isSafeInteger(item.id) && item.id > 0 &&
          "name" in item && typeof item.name === "string"
        )) throw new Error();
        if (!controller.signal.aborted) {
          setCategories(list);
          setCategoryId(prev => list.some((item: Category) => item.id === prev) ? prev : "");
          setCategoryStatus("ready");
        }
      } catch {
        if (!controller.signal.aborted) {
          setCategories([]);
          setCategoryStatus("error");
        }
      }
    }
    void loadCategories();
    return () => controller.abort();
  }, [userId, retry]);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    // 편집기 내부의 도구 버튼은 게시글 저장 버튼으로 처리하지 않습니다.
    const submitter = (event.nativeEvent as SubmitEvent).submitter;
    if (submitter && submitter.id !== "post-submit") return;
    if (userId === 0) return; if (savingRef.current || !editorReady || categoryStatus !== "ready") return;
    const markdown = editorRef.current?.getMarkdown() ?? content;
    setContent(markdown);
    setNotice("");
    if (!title.trim()) { setNotice("제목을 입력해 주세요."); return; }
    if (typeof categoryId !== "number" || !categories.some(c => c.id === categoryId)) { setNotice("카테고리를 선택해 주세요."); return; }
    if (!markdown.trim()) { setNotice("본문을 작성해 주세요."); return; }
    const validation = validatePostMarkdown(markdown);
    if (validation) { setNotice(validation); return; }

    const body: PostRequest = { categoryId, title: title.trim(), content: markdown };
    savingRef.current = true;
    setSaving(true);
    try {
      const result = await apiRequest(postId === null ? "/posts" : `/posts/${postId}`, postId === null ? "POST" : "PUT", body) as PostIdResponse;
      if (!Number.isSafeInteger(result?.id) || result.id <= 0) {
        setNotice("게시글 저장 결과를 확인하지 못했습니다. 목록을 확인해 주세요.");
        return;
      }
      router.push(`/posts/${result.id}`);
    } catch (error) {
      setNotice(error instanceof Error ? error.message : "게시글을 저장하지 못했습니다. 잠시 후 다시 시도해 주세요.");
    } finally {
      savingRef.current = false;
      setSaving(false);
    }
  }

  return (
    <main className={styles.page}>
      <div className={styles.heading}>
        <Link className={styles.back} href="/posts"><ArrowLeft size={17} aria-hidden="true" /> 게시글 목록</Link>
        <h1>{postId === null ? "게시글 작성" : "게시글 수정"}</h1>
      </div>
      <form id="post-form" className={styles.form} onSubmit={handleSubmit} noValidate>
        <div className={styles.field}>
          <label htmlFor="post-title">제목</label>
          <input id="post-title" name="title" value={title} onChange={e => setTitle(e.target.value)} placeholder="제목을 입력해 주세요." disabled={saving} required />
        </div>

        <div className={styles.field}>
          <label htmlFor="post-category">카테고리</label>
          <div className={styles.selectWrap}>
            <select id="post-category" name="categoryId" value={categoryId} onChange={e => setCategoryId(e.target.value ? Number(e.target.value) : "")} required disabled={saving || categoryStatus !== "ready" || categories.length === 0}>
              <option value="" disabled>{categoryStatus === "loading" ? "불러오는 중…" : "카테고리를 선택해 주세요."}</option>
              {categories.map(category => <option key={category.id} value={category.id}>{category.name}</option>)}
            </select>
            <ChevronDown size={18} aria-hidden="true" />
          </div>
          {categoryStatus === "error" && <p className={styles.fieldNotice} role="alert">카테고리를 불러오지 못했습니다. <button type="button" className={styles.retry} onClick={() => setRetry(n => n + 1)}>다시 시도</button></p>}
          {categoryStatus === "ready" && categories.length === 0 && <p className={styles.fieldNotice}>선택 가능한 카테고리가 없습니다.</p>}
        </div>

        <div className={styles.field}>
          <div className={styles.editorLabel}><span id="post-content-label">본문</span>{draftApplied && <span className={styles.draftStatus}><Check size={15} aria-hidden="true" /> AI 초안 적용됨</span>}</div>
          {draftReady && <MarkdownEditor initialValue={initialContent} onChange={setContent} onReady={setEditorReady} editorRef={editorRef} disabled={saving} />}
          <p className={styles.hint}>이미지는 링크로 추가해 주세요.</p>
        </div>

        <div className={styles.footer}>
          <p className={styles.notice} role="status">{notice}</p>
          <div className={styles.actions}>
            <Link className={styles.cancel} href={postId === null ? "/posts" : `/posts/${postId}`}>취소</Link>
            <button className={styles.publish} id="post-submit" type="submit" disabled={userId === 0 || saving || !editorReady || categoryStatus !== "ready" || categories.length === 0}>{saving ? "저장 중…" : postId === null ? "게시글 등록" : "수정 완료"}</button>
          </div>
        </div>
      </form>
    </main>
  );
}

