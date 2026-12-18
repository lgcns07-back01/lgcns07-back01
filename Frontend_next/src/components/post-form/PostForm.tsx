"use client";

import Link from "next/link";
import { ArrowLeft, Check, ChevronDown } from "lucide-react";
import { usePathname, useSearchParams } from "next/navigation";
import { useCallback, useEffect, useLayoutEffect, useRef, useState, type FormEvent, type CSSProperties } from "react";
import type { Crepe } from "@milkdown/crepe";
import { useAuth } from "@/components/auth-context";
import { validatePostMarkdown } from "@/lib/post-markdown";
import type { Category } from "@/types/post";
import {draftUrl, type DraftInput} from "@/lib/drafts";
import { positiveId } from "@/lib/edit-api";
import { loadEditorSession, type EditorSession } from "./edit-session";
import { DRAFT_SAVED_NOTICE, useEditorPersistence } from "./useEditorPersistence";
import AiWritingPanel from "./AiWritingPanel";
import MarkdownEditor from "./MarkdownEditor";
import styles from "./post-form.module.css";

type Props = { postId?: number | null; routeDraftId?: number };
export default function PostForm({ postId = null, routeDraftId }: Props) {
  const { user, loadingUser } = useAuth();
  const params = useSearchParams();
  const pathname = usePathname();
  const pathDraftId = pathname.match(/^\/drafts\/(\d+)\/edit$/)?.[1];
  const [navigation,setNavigation] = useState<{path:string; generation:number; promoted:number|null; aiRequest:string|null}>({path:pathname,generation:0,promoted:null,aiRequest:null});
  // Native history preserves the current route tree. If a saved URL is
  // restored from browser history, resolve its draft ID from that URL.
  if (navigation.path !== pathname || (navigation.promoted !== null && (!user || loadingUser))) {
    const isPromotion = !!user && !loadingUser && navigation.promoted !== null && pathname === draftUrl(navigation.promoted);
    setNavigation({path:pathname,generation:navigation.generation+(isPromotion?0:1),promoted:isPromotion?navigation.promoted:null,aiRequest:isPromotion?navigation.aiRequest:null});
  }
  const livePromotion = routeDraftId === undefined && navigation.promoted !== null;
  const rawDraft = params.get("draftId");
  const requestedDraft = livePromotion ? null : routeDraftId ?? (pathDraftId !== undefined ? Number(pathDraftId) : rawDraft === null ? null : Number(rawDraft));
  const canonical = routeDraftId !== undefined || (pathDraftId !== undefined && !livePromotion);
  const aiRequest = livePromotion ? navigation.aiRequest : requestedDraft === null ? params.get("aiRequestId") : null;
  function promoteDraft(id:number) {
    window.history.replaceState(null,"",draftUrl(id));
    setNavigation(previous=>({...previous,promoted:id,aiRequest}));
  }
  if (loadingUser) return <main className={styles.page}><p role="status">회원 정보를 확인하는 중입니다.</p></main>;
  if (!user) return <main className={styles.page}><h1>게시글 작성</h1><p className={styles.signIn}>로그인 후 이용할 수 있습니다.</p><Link className={styles.back} href="/">홈으로 이동</Link></main>;
  if (requestedDraft !== null && (!positiveId(requestedDraft) || (!canonical && !/^\d+$/.test(rawDraft ?? "")))) return <main className={styles.page}>임시저장 글을 불러올 수 없습니다.</main>;
  return <EditorLoader key={`${user.id}:${postId}:${requestedDraft}:${aiRequest}:${navigation.generation}`} userId={user.id} postId={postId} requestedDraft={requestedDraft} aiRequest={aiRequest} canonical={canonical} promoteDraft={promoteDraft}/>;
}
function EditorLoader({userId,postId,requestedDraft,aiRequest,canonical,promoteDraft}:{userId:number;postId:number|null;requestedDraft:number|null;aiRequest:string|null;canonical:boolean;promoteDraft:(id:number)=>void}) {
  const [session,setSession] = useState<EditorSession|null>(null);
  const [error,setError] = useState("");
  const [retry,setRetry] = useState(0);
  const load = useRef<Promise<EditorSession>|null>(null);
  useEffect(()=>{
    let current=true;
    // Keep a single preview request through Strict Mode's effect replay.
    const token=sessionStorage.getItem("accessToken");
    load.current ??= loadEditorSession(userId,postId,requestedDraft,aiRequest,canonical);
    load.current.then(value=>{
      if(current && token===sessionStorage.getItem("accessToken")) {setSession(value);setError("");}
    }).catch(e=>{if(current && token===sessionStorage.getItem("accessToken"))setError(e instanceof Error?e.message:"편집 정보를 불러오지 못했습니다.");});
    return ()=>{current=false;};
  },[userId,postId,requestedDraft,aiRequest,canonical,retry]);
  if(error)return <main className={styles.page}><p role="alert">{error}</p><div className="mt-4 flex gap-3">{aiRequest===null&&<button className={styles.cancel} type="button" onClick={()=>{load.current=null;setError("");setRetry(n=>n+1);}}>다시 시도</button>}<Link href="/mypage/drafts">임시저장 목록</Link><Link href="/posts">게시글 목록</Link></div></main>;
  if(!session)return <main className={styles.page}><p role="status">편집 정보를 불러오는 중입니다.</p></main>;
  return <PostFormContent userId={userId} session={session} promoteDraft={promoteDraft}/>;
}
function PostFormContent({userId,session,promoteDraft}:{userId:number;session:EditorSession;promoteDraft:(id:number)=>void}) {
  const [title, setTitle] = useState(session.input.title);
  const [categoryId, setCategoryId] = useState<number | "">(session.input.categoryId ?? "");
  const [editorRevision,setEditorRevision]=useState(0);
  const [initialContent, setInitialContent] = useState(session.input.content);
  const [content, setContent] = useState(session.input.content);
  const [draftApplied, setDraftApplied] = useState(session.mode==="ai");
  const [categories, setCategories] = useState<Category[]>([]);
  const [categoryStatus, setCategoryStatus] = useState<"loading" | "ready" | "error">("loading");
  const [retry, setRetry] = useState(0);
  const [editorReady, setEditorReady] = useState(false);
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
  const workflow = useEditorPersistence(session,setNotice,userId,promoteDraft);
  const {draftId,kind,originalId:postId,busy,moving,savedPostId,blocked,pendingFirst,uncertain,comparison,expired}=workflow;
  const saving = busy!==null || moving;
  const orphan = kind==="EDIT" && (postId===null || blocked==="DRAFT_004");
  const draftSaving = busy==="save" || busy==="copy";
  const defaultCategory = useRef(session.kind==="NEW" && session.mode!=="draft");
  const editorReadyRef=useRef(false);
  const onEditorReady=useCallback((value:boolean)=>{editorReadyRef.current=value;setEditorReady(value);},[]);
  const edited = useRef(workflow.markEdited);
  useLayoutEffect(()=>{edited.current=workflow.markEdited;},[workflow.markEdited]);
  const changeContent=useCallback((value:string)=>{setContent(value);if(editorReadyRef.current)edited.current();},[]);
  useEffect(() => {
    const controller = new AbortController();
    const base = process.env.NEXT_PUBLIC_API_BASE_URL || process.env.NEXT_PUBLIC_AUTH_API_URL;
    async function loadCategories() {
      try {
        if (!base) throw new Error();
        const response = await fetch(`${base.replace(/\/$/, "")}/api/categories`, {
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
          if (defaultCategory.current) {
            defaultCategory.current=false;
            setCategoryId(prev=>prev==="" ? (list[0]?.id??"") : prev);
          }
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


  function readInput():DraftInput {
    const raw = editorRef.current?.getMarkdown() ?? content;
    return {title,content:raw,categoryId:typeof categoryId==="number" && (categoryStatus!=="ready" || categories.some(c=>c.id===categoryId)) ? categoryId : null};
  }
  function validate(input:DraftInput,publish:boolean) {
    if (input.title.length>255) return "제목은 255자 이하로 입력해 주세요.";
    if (!input.title.trim() && !input.content.trim()) return "제목 또는 본문을 입력해 주세요.";
    if (publish && !input.title.trim()) return "제목을 입력해 주세요.";
    if (publish && input.categoryId===null) return "카테고리를 선택해 주세요.";
    if (publish && !input.content.trim()) return "본문을 작성해 주세요.";
    return validatePostMarkdown(input.content);
  }
  async function handleDraftSave(copy=false) {
    if(saving || !editorReady || savedPostId!==null || uncertain) return;
    const input=readInput();
    const error=validate(input,false);
    // The first uncertain request must be retried unchanged, even when current fields differ.
    if(error && !pendingFirst){setNotice(error);return;}
    await workflow.save(input,false,copy,error);
  }
  async function handleSubmit(event:FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const submitter=(event.nativeEvent as SubmitEvent).submitter;
    if(submitter && submitter.id!=="post-submit")return;
    if(saving || !editorReady || categoryStatus!=="ready" || orphan || pendingFirst || uncertain || blocked || (expired && session.mode==="ai" && draftId===null))return;
    const input=readInput();const error=validate(input,true);
    if(error){setNotice(error);return;}
    await workflow.save(input,true);
  }
  function readEditor(){return {title,content:editorRef.current?.getMarkdown()??content};}
  function applyEditor(d:{title:string;content:string}){
    const error=validatePostMarkdown(d.content);if(error)throw new Error(error);
    if(d.title.length>255)throw new Error("제목은 255자 이하로 입력해 주세요.");
    workflow.markEdited();setTitle(d.title);setContent(d.content);setEditorReady(false);setInitialContent(d.content);setEditorRevision(v=>v+1);setDraftApplied(true);
  }
  const disableSave = saving || !editorReady || savedPostId!==null || !!uncertain || (!!blocked && !["POST_004","DRAFT_003","DRAFT_004"].includes(blocked)) || (expired && draftId===null && !pendingFirst);
  const disablePublish = saving || !editorReady || !!blocked || pendingFirst || !!uncertain || orphan || savedPostId!==null || categoryStatus!=="ready" || categories.length===0 || (expired && session.mode==="ai" && draftId===null);
  return (
    <main className={`${styles.page} ${userId>0?styles.aiPage:""}`}>
      <div ref={workspaceRef} className={userId>0?styles.aiWorkspace:undefined} style={assistantHeight === undefined ? undefined : ({ "--assistant-initial-height": `${assistantHeight}px` } as CSSProperties)}>
      <div className={styles.editorColumn}>
      <div className={styles.heading}>
        <Link className={styles.back} href="/posts"><ArrowLeft size={17} aria-hidden="true" /> 게시글 목록</Link>
        <div className={styles.headingRow}>
          <h1>{kind === "NEW" ? "게시글 작성" : "게시글 수정"}</h1>
          <div className={styles.actions}>
            <span className={styles.saveNotice} role="status">{notice === DRAFT_SAVED_NOTICE ? notice : ""}</span>
            {<button type="button" className={styles.cancel} disabled={disableSave} onClick={()=>void handleDraftSave()}>{draftSaving ? "임시저장 중…" : pendingFirst ? "저장 결과 확인" : "임시저장"}</button>}
            {savedPostId !== null && <Link className={styles.cancel} href={`/posts/${savedPostId}`}>등록한 글 보기</Link>}
            <button className={styles.publish} id="post-submit" type="submit" form="post-form" disabled={disablePublish}>{busy==="publish" ? "저장 중…" : kind==="NEW" ? "등록" : "수정 완료"}</button>
          </div>
        </div>
      </div>
      <form id="post-form" className={styles.form} onSubmit={handleSubmit} noValidate>
        <div className={styles.metadataRow}>
          <div className={styles.field}>
            <label htmlFor="post-category">카테고리</label>
            <div className={styles.selectWrap}>
              <select id="post-category" name="categoryId" value={categoryId} onChange={e => {setCategoryId(e.target.value ? Number(e.target.value) : "");workflow.markEdited();}} required disabled={saving || savedPostId !== null || categoryStatus !== "ready" || categories.length === 0}>
                {<option value="">{categoryStatus === "loading" ? "불러오는 중…" : "카테고리 선택"}</option>}
                {categoryStatus==="ready" && typeof categoryId==="number" && !categories.some(c=>c.id===categoryId) && <option value={categoryId} disabled>삭제된 카테고리 — 다시 선택해 주세요</option>}
                {categories.map(category => <option key={category.id} value={category.id}>{category.name}</option>)}
              </select>
              <ChevronDown size={18} aria-hidden="true" />
            </div>
            {categoryStatus === "error" && <p className={styles.fieldNotice} role="alert">카테고리를 불러오지 못했습니다. <button type="button" className={styles.retry} onClick={() => {setCategoryStatus("loading");setRetry(n => n + 1);}}>다시 시도</button></p>}
            {categoryStatus === "ready" && categories.length === 0 && <p className={styles.fieldNotice}>선택 가능한 카테고리가 없습니다.</p>}
          </div>

          <div className={styles.field}>
            <label htmlFor="post-title">제목</label>
            <input id="post-title" name="title" value={title} onChange={e => {setTitle(e.target.value);workflow.markEdited();}} maxLength={255} placeholder="제목을 입력해 주세요." disabled={saving || savedPostId !== null} required />
          </div>
        </div>

        <div className={styles.field}>
          <div className={styles.editorLabel}><span id="post-content-label">본문</span>{draftApplied && <span className={styles.draftStatus}><Check size={15} aria-hidden="true" /> AI 초안 적용됨</span>}</div>
          {<MarkdownEditor key={editorRevision} initialValue={initialContent} onChange={changeContent} onReady={onEditorReady} editorRef={editorRef} disabled={saving || savedPostId !== null} />}
          <p className={styles.hint}>이미지는 링크로 추가해 주세요.</p>
        </div>

        <p className={styles.notice} role="status">{notice === DRAFT_SAVED_NOTICE ? "" : notice}</p>
        {(orphan || expired || blocked || pendingFirst || uncertain) && <section className="rounded-lg border border-amber-200 bg-amber-50 p-4 text-sm text-gray-800" role="status">
          {orphan && <p>원문이 삭제되었습니다. 이 초안은 발행할 수 없습니다. 내용을 새 글로 복사할 수 있습니다.</p>}
          {expired && draftId===null && <p>편집 기록이 만료되었습니다. 입력은 유지됩니다. 최신 원문과 비교해 주세요.</p>}
          {pendingFirst && <p>같은 UUID와 최초 요청을 확인하기 전에는 등록하거나 발행할 수 없습니다.</p>}
          {uncertain && <p>처리 결과가 확인되지 않았습니다. 중복 저장·발행을 방지하기 위해 결과를 먼저 확인해 주세요.</p>}
          {blocked==="POST_004" || blocked==="DRAFT_003" ? <p>다른 곳에서 원문이 변경되었습니다. 최신 원문과 비교한 후 새 편집을 시작해 주세요.</p> : null}
          <div className="mt-3 flex flex-wrap items-center gap-3">
            {orphan && <button type="button" className={styles.cancel} disabled={disableSave} onClick={()=>void handleDraftSave(true)}>새 글로 복사</button>}
            {(uncertain||blocked||expired)&&<button type="button" className={styles.cancel} disabled={saving} onClick={()=>void workflow.checkLatest()}>서버 상태 확인</button>}
            {postId!==null && (blocked==="POST_004"||blocked==="DRAFT_003"||expired||blocked==="DRAFT_007") && <a href={`/posts/${postId}/edit`} target="_blank" rel="noopener noreferrer" className="underline">최신 원문 새 창에서 편집</a>}
            <Link href="/mypage/drafts" target="_blank" className="underline">임시저장 목록</Link><Link href="/mypage/posts" target="_blank" className="underline">내 게시글</Link>
          </div>
          {(comparison?.draft||comparison?.post)&&<div className="mt-4 grid gap-3 sm:grid-cols-2">
            <div><strong>현재 편집 내용</strong><p>{title}</p><pre className="mt-2 max-h-60 overflow-auto whitespace-pre-wrap rounded bg-white p-2">{content}</pre></div>
            <div><strong>서버 최신 내용</strong><p>{(comparison.draft??comparison.post)?.title}</p><pre className="mt-2 max-h-60 overflow-auto whitespace-pre-wrap rounded bg-white p-2">{(comparison.draft??comparison.post)?.content}</pre></div>
            {comparison.draft&&<button type="button" className={styles.cancel} disabled={saving} onClick={workflow.acceptLatestDraft}>현재 내용을 유지하고 최신 초안 버전 사용</button>}
          </div>}
        </section>}
      </form>
      </div>
      {userId>0&&<AiWritingPanel hidden={false} postId={postId} read={readEditor} apply={applyEditor} ready={editorReady&&!saving&&!pendingFirst&&!uncertain&&savedPostId===null}/>}
      </div>
    </main>
  );
}

