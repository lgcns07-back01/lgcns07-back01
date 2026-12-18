"use client";

import Link from "next/link";
import { ArrowLeft, Check, ChevronDown } from "lucide-react";
import { useRouter, useSearchParams } from "next/navigation";
import { useEffect, useRef, useState, type FormEvent, type CSSProperties } from "react";
import type { Crepe } from "@milkdown/crepe";
import { useAuth } from "@/components/auth-context";
import { apiRequest, type ChatDraft } from "@/lib/chat";
import { validatePostMarkdown } from "@/lib/post-markdown";
import type { Category, PostIdResponse, PostRequest } from "@/types/post";
import { getDraft, saveDraft, publishDraft } from "@/lib/drafts";
import AiWritingPanel from "./AiWritingPanel";
import MarkdownEditor from "./MarkdownEditor";
import styles from "./post-form.module.css";

type Props = {
  postId?: number | null;
  initialValues?: PostRequest;
  basePostUpdatedAt?: string | null;
};

export default function PostForm({ postId = null, initialValues, basePostUpdatedAt = null }: Props) {
  const { user, loadingUser } = useAuth();
  const params = useSearchParams();
  const rawDraft = params.get("draftId");
  const requestedDraft = rawDraft === null ? null : Number(rawDraft);
  if (loadingUser) return <main className={styles.page}><p role="status">회원 정보를 확인하는 중입니다.</p></main>;
  if (!user && !(process.env.NODE_ENV === "development" && postId === null)) return <main className={styles.page}><h1>게시글 작성</h1><p className={styles.signIn}>로그인 후 게시글을 작성할 수 있습니다.</p><Link className={styles.back} href="/">홈으로 이동</Link></main>;
  if (rawDraft !== null && (!user || !Number.isSafeInteger(requestedDraft) || Number(requestedDraft) <= 0)) return <main className={styles.page}>임시저장 글을 불러올 수 없습니다.</main>;
  return <PostFormContent requestedDraft={requestedDraft} key={`${user?.id ?? 0}:${postId}:${rawDraft}`} userId={user?.id ?? 0} postId={postId} initialValues={initialValues} basePostUpdatedAt={basePostUpdatedAt} />;
}

function PostFormContent({ userId, postId = null, initialValues, requestedDraft, basePostUpdatedAt = null }: Props & { userId: number; requestedDraft: number | null }) {
  const router = useRouter();

  const [title, setTitle] = useState(initialValues?.title ?? "");
  const [categoryId, setCategoryId] = useState<number | "">(initialValues?.categoryId ?? "");
  const [editorRevision,setEditorRevision]=useState(0);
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
  const workspaceRef = useRef<HTMLDivElement>(null);
  const [assistantHeight, setAssistantHeight] = useState<number>();
  const measuredHeight = useRef<number | undefined>(undefined);
  useEffect(() => {
    const workspace = workspaceRef.current;
    const shell = workspace?.querySelector<HTMLElement>(`.${styles.editorShell}`);
    const column = workspace?.querySelector<HTMLElement>(`.${styles.editorColumn}`);
    if (!workspace || !shell || !column || !editorReady || !userId) return;
    const measure = () => {
      if (window.innerWidth <= 800) return;
      // Keep the initial height when the document grows; remeasure empty editors.
      if (content.trim() && measuredHeight.current !== undefined) return;
      const height = Math.round(shell.getBoundingClientRect().bottom - workspace.getBoundingClientRect().top);
      if (height > 0) {
        measuredHeight.current = height;
        setAssistantHeight(height);
      }
    };
    measure();
    const observer = new ResizeObserver(measure);
    observer.observe(shell);
    observer.observe(column);
    window.addEventListener("resize", measure);
    return () => { observer.disconnect(); window.removeEventListener("resize", measure); };
  }, [editorReady, editorRevision, userId, content]);
  const savingRef = useRef(false);
  const draftRead = useRef(false);
  const [draftId, setDraftId] = useState(requestedDraft);
  const [version,setVersion] = useState<number | null>(null);
  const requestId = useRef<string | null>(null);
  const [draftError, setDraftError] = useState(false);
  const [draftSaving, setDraftSaving] = useState(false);
  const [savedPostId, setSavedPostId] = useState<number | null>(null);

  useEffect(() => {
    if (requestedDraft !== null) {
      const controller = new AbortController();
      getDraft(requestedDraft, controller.signal).then(draft => {
        if (controller.signal.aborted) return;
        const error = validatePostMarkdown(draft.content);
        if (error) throw new Error(error);
        if (draft.originalPostId !== postId) throw new Error("임시저장 글의 원본이 일치하지 않습니다.");
        setVersion(draft.version);
        setTitle(draft.title ?? ""); setCategoryId(draft.categoryId ?? "");
        setInitialContent(draft.content); setContent(draft.content); setDraftReady(true);
      }).catch(error => { if (!controller.signal.aborted) { setDraftError(true); setNotice(error.message); } });
      return () => controller.abort();
    }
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
  }, [postId, requestedDraft]);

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

  useEffect(() => {
    if (!draftReady || categoryStatus !== "ready") return;
    setCategoryId(prev => categories.some(item => item.id === prev) ? prev : (categories[0]?.id ?? ""));
  }, [draftReady, categoryStatus, categories]);

  async function handleDraftSave() {
    if (!userId || savingRef.current || !editorReady || savedPostId !== null) return;
    const markdown = editorRef.current?.getMarkdown() ?? content;
    if (!title.trim() && !markdown.trim()) { setNotice("제목 또는 본문을 입력해 주세요."); return; }
    const error = validatePostMarkdown(markdown);
    if (error) { setNotice(error); return; }
    savingRef.current = true; setSaving(true); setDraftSaving(true); setNotice("");
    try {
      requestId.current ??= crypto.randomUUID();
      const saved = await saveDraft(draftId, { title: title.trim(), content: markdown, categoryId: typeof categoryId === "number" ? categoryId : null }, version, requestId.current, postId, basePostUpdatedAt);
      setDraftId(saved.draftId); setVersion(saved.version); setNotice("임시저장되었습니다.");
    } catch (error) { setNotice(error instanceof Error ? error.message : "임시저장에 실패했습니다."); }
    finally { savingRef.current = false; setSaving(false); setDraftSaving(false); }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    // 편집기 내부의 도구 버튼은 게시글 저장 버튼으로 처리하지 않습니다.
    const submitter = (event.nativeEvent as SubmitEvent).submitter;
    if (submitter && submitter.id !== "post-submit") return;
    if (userId === 0 || savedPostId !== null) return; if (savingRef.current || !editorReady || categoryStatus !== "ready") return;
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
      let result: PostIdResponse;
      if (draftId !== null) {
        requestId.current ??= crypto.randomUUID();
        const saved = await saveDraft(draftId, body, version, requestId.current, postId, basePostUpdatedAt);
        setVersion(saved.version);
        const published = await publishDraft(draftId, saved.version);
        result = {id: published.postId};
      } else {
        result = await apiRequest(postId === null ? "/posts" : `/posts/${postId}`, postId === null ? "POST" : "PUT", body) as PostIdResponse;
      }
      if (!Number.isSafeInteger(result?.id) || result.id <= 0) throw new Error("게시글 저장 결과를 확인하지 못했습니다.");
      setSavedPostId(result.id);
      router.push(`/posts/${result.id}`);
    } catch (error) {
      setNotice(error instanceof Error ? error.message : "게시글을 저장하지 못했습니다. 잠시 후 다시 시도해 주세요.");
    } finally {
      savingRef.current = false;
      setSaving(false);
    }
  }

  function readEditor(){return {title,content:editorRef.current?.getMarkdown() ?? content};}
  function applyEditor(d:{title:string;content:string}){const error=validatePostMarkdown(d.content);if(error){throw new Error(error);}setTitle(d.title);setContent(d.content);setEditorReady(false);setInitialContent(d.content);setEditorRevision(v=>v+1);setDraftApplied(true);}
  return (
    <main className={`${styles.page} ${userId>0?styles.aiPage:""}`}>
      <div ref={workspaceRef} className={userId>0?styles.aiWorkspace:undefined} style={assistantHeight === undefined ? undefined : ({ "--assistant-initial-height": `${assistantHeight}px` } as CSSProperties)}>
      <div className={styles.editorColumn}>
      <div className={styles.heading}>
        <Link className={styles.back} href="/posts"><ArrowLeft size={17} aria-hidden="true" /> 게시글 목록</Link>
        <div className={styles.headingRow}>
          <h1>{postId === null ? "게시글 작성" : "게시글 수정"}</h1>
          {!draftError && (
            <div className={styles.actions}>
            {<button type="button" className={styles.cancel} disabled={!userId || saving || !editorReady || savedPostId !== null} onClick={handleDraftSave}>{draftSaving ? "임시저장 중…" : "임시저장"}</button>}
            {savedPostId !== null && <Link className={styles.cancel} href={`/posts/${savedPostId}`}>등록한 글 보기</Link>}
            <button className={styles.publish} id="post-submit" type="submit" form="post-form" disabled={userId === 0 || savedPostId !== null || saving || !editorReady || categoryStatus !== "ready" || categories.length === 0}>{saving ? "저장 중…" : postId === null ? "등록" : "수정 완료"}</button>
          </div>
          )}
        </div>
      </div>
      {draftError ? <p role="alert">{notice} <Link href="/mypage/drafts">임시저장 목록으로 이동</Link></p> : <form id="post-form" className={styles.form} onSubmit={handleSubmit} noValidate>
        <div className={styles.metadataRow}>
          <div className={styles.field}>
            <label htmlFor="post-category">카테고리</label>
            <div className={styles.selectWrap}>
              <select id="post-category" name="categoryId" value={categoryId} onChange={e => setCategoryId(e.target.value ? Number(e.target.value) : "")} required disabled={saving || savedPostId !== null || categoryStatus !== "ready" || categories.length === 0}>
                {(categoryStatus !== "ready" || categories.length === 0) && <option value="" disabled>{categoryStatus === "loading" ? "불러오는 중…" : "카테고리 없음"}</option>}
                {categories.map(category => <option key={category.id} value={category.id}>{category.name}</option>)}
              </select>
              <ChevronDown size={18} aria-hidden="true" />
            </div>
            {categoryStatus === "error" && <p className={styles.fieldNotice} role="alert">카테고리를 불러오지 못했습니다. <button type="button" className={styles.retry} onClick={() => setRetry(n => n + 1)}>다시 시도</button></p>}
            {categoryStatus === "ready" && categories.length === 0 && <p className={styles.fieldNotice}>선택 가능한 카테고리가 없습니다.</p>}
          </div>

          <div className={styles.field}>
            <label htmlFor="post-title">제목</label>
            <input id="post-title" name="title" value={title} onChange={e => setTitle(e.target.value)} placeholder="제목을 입력해 주세요." disabled={saving || savedPostId !== null} required />
          </div>
        </div>

        <div className={styles.field}>
          <div className={styles.editorLabel}><span id="post-content-label">본문</span>{draftApplied && <span className={styles.draftStatus}><Check size={15} aria-hidden="true" /> AI 초안 적용됨</span>}</div>
          {draftReady && <MarkdownEditor key={editorRevision} initialValue={initialContent} onChange={setContent} onReady={setEditorReady} editorRef={editorRef} disabled={saving || savedPostId !== null} />}
          <p className={styles.hint}>이미지는 링크로 추가해 주세요.</p>
        </div>

        <p className={styles.notice} role="status">{notice}</p>
      </form>}
      </div>
      {userId>0&&<AiWritingPanel hidden={false} postId={postId} read={readEditor} apply={applyEditor} ready={editorReady&&!saving&&!draftError&&savedPostId===null}/>}
      </div>
    </main>
  );
}

