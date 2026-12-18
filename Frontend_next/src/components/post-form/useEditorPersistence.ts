"use client";
import {useEffect, useRef, useState} from "react";
import {useRouter} from "next/navigation";
import {ApiError, isUncertain, validVersion} from "@/lib/edit-api";
import {createDraft, updateDraft, getDraft, publishDraft, renewEdit, sameDraftInput, draftUrl, type Draft, type DraftCreate, type DraftInput, type DraftKind} from "@/lib/drafts";
import {createPost, getPost, updatePost} from "@/lib/posts";
import type {PostDetail} from "@/types/post";
import type {EditorSession} from "./edit-session";

type CreateAttempt = { body: DraftCreate; kind: DraftKind; copy: boolean };
type Uncertain = {kind:"update" | "publish" | "direct"; input: DraftInput; version:number | null};
type Comparison = {draft?: Draft; post?: PostDetail};
const errorText = (e: unknown) => e instanceof Error ? e.message : "요청을 처리하지 못했습니다.";
const codeOf = (e: unknown) => e instanceof ApiError ? e.code : undefined;

export const DRAFT_SAVED_NOTICE = "임시저장되었습니다.";
const savedNoticeKey = (userId:number, draftId:number) => `post-form:saved-notice:${userId}:${draftId}`;

export function useEditorPersistence(session: EditorSession, setNotice: (s:string)=>void, userId:number, promoteDraft:(id:number)=>void) {
  const router = useRouter();
  const [draftId,setDraftId] = useState<number|null>(session.draft?.draftId ?? null);
  const [version,setVersion] = useState<number|null>(session.draft?.version ?? null);
  const [kind,setKind] = useState(session.kind);
  const [originalId,setOriginalId] = useState(session.originalPostId);
  const [expiresAt,setExpiresAt] = useState(session.expiresAt);
  const [busy,setBusy] = useState<"save" | "publish" | "renew" | "check" | "copy" | null>(null);
  const [moving,setMoving] = useState(false);
  const [savedPostId,setSavedPostId] = useState<number|null>(null);
  const [pendingFirst,setPendingFirst] = useState(false);
  const [uncertain,setUncertain] = useState<Uncertain|null>(null);
  const [blocked,setBlocked] = useState<string|null>(null);
  const [comparison,setComparison] = useState<Comparison|null>(null);
  const [expired,setExpired] = useState(()=>!!session.expiresAt && Date.parse(session.expiresAt)<=Date.now());
  const lock = useRef(false);
  const alive = useRef(false);
  const token = useRef<string|null>(null);
  const requestId = useRef(session.requestId);
  const first = useRef<CreateAttempt|null>(null);
  const lastSaved = useRef<DraftInput|null>(session.draft ? session.input : null);
  const lastEdit = useRef(0);
  const expiry = useRef(session.expiresAt);
  const lastRenew = useRef(0);
  const renewed = useRef<AbortController|null>(null);
  const active = () => alive.current && !!token.current && sessionStorage.getItem("accessToken") === token.current;
  function requireActive() { if (!active()) throw new ApiError("로그인 또는 편집 화면이 변경되었습니다.",401,"AUTH_001"); }
  function markEdited() { lastEdit.current = Date.now(); }
  useEffect(()=>{
    alive.current = true;
    token.current = sessionStorage.getItem("accessToken");
    return ()=>{alive.current=false;renewed.current?.abort();};
  },[]);
  // Carry the success message across the first save's route change, once.
  const initialDraftId = session.draft?.draftId;
  useEffect(()=>{
    if (initialDraftId === undefined) return;
    try {
      const key = savedNoticeKey(userId, initialDraftId);
      const savedAt = sessionStorage.getItem(key);
      if (savedAt !== null) {
        sessionStorage.removeItem(key);
        if (Date.now() - Number(savedAt) < 60000) setNotice(DRAFT_SAVED_NOTICE);
      }
    } catch { /* Storage may be unavailable; saving still succeeds. */ }
  },[initialDraftId,userId,setNotice]);
  useEffect(()=>{
    if (draftId !== null || !expiresAt || !requestId.current || blocked || pendingFirst || uncertain) return;
    const tick = async () => {
      const now = Date.now();
      const remaining = Date.parse(expiry.current!) - now;
      setExpired(remaining <= 0);
      if (remaining <= 0 || remaining > 300000 || document.visibilityState !== "visible" ||
          now-lastEdit.current > 300000 || now-lastRenew.current < 30000 || lock.current || !active()) return;
      const id = requestId.current!;
      const c = new AbortController(); renewed.current = c;
      lock.current = true; lastRenew.current=now;setBusy("renew");
      try {
        const next = await renewEdit(id,c.signal);
        if (!c.signal.aborted && active() && requestId.current === id) {
          expiry.current=next.expiresAt;setExpiresAt(next.expiresAt);setExpired(false);
        }
      } catch(e) {
        if (!c.signal.aborted && active()) {
          if (codeOf(e)==="DRAFT_007") {setExpired(true);setBlocked("DRAFT_007");}
          setNotice(errorText(e));
        }
      } finally {
        if (renewed.current === c) {renewed.current=null;lock.current=false;if(active())setBusy(null);}
      }
    };
    void tick();
    const timer=window.setInterval(()=>void tick(),15000);
    const visibility=()=>void tick();
    document.addEventListener("visibilitychange",visibility);
    return ()=>{window.clearInterval(timer);document.removeEventListener("visibilitychange",visibility);};
  },[draftId,expiresAt,pendingFirst,uncertain,blocked,setNotice]);
  useEffect(()=>{
    if (!pendingFirst && !uncertain && !busy) return;
    const beforeUnload = (e:BeforeUnloadEvent)=>{e.preventDefault(); e.returnValue="";};
    window.addEventListener("beforeunload",beforeUnload);
    return ()=>window.removeEventListener("beforeunload",beforeUnload);
  },[pendingFirst,uncertain,busy]);

  function setConflict(e: unknown) {
    const code=codeOf(e);
    if (code && ["POST_001","POST_002","POST_004","DRAFT_001","DRAFT_002","DRAFT_003","DRAFT_004","DRAFT_005","DRAFT_007","AUTH_001","AUTH_002","AUTH_003"].includes(code)) setBlocked(code);
    setNotice(errorText(e));
  }
  function moveToDraft(id:number) {
    if (window.location.pathname !== draftUrl(id) || window.location.search) {
      // For a new editor, change only the URL. Keep the live Crepe
      // instance, its undo history, AI conversation, and acknowledged version.
      if ((session.mode === "new" || (session.mode === "ai" && session.kind === "NEW")) && window.location.pathname === "/posts/new") {
        try { promoteDraft(id); return; } catch { /* Full navigation is the fallback. */ }
      }
      try { sessionStorage.setItem(savedNoticeKey(userId,id),String(Date.now())); } catch { /* Keep the in-page notice. */ }
      setMoving(true); router.replace(draftUrl(id),{scroll:false});
    }
  }
  function moveToPost(id:number) { setSavedPostId(id);setMoving(true);router.replace(`/posts/${id}`); }

  async function firstSave(input:DraftInput, copy=false) {
    // Retain the original JSON, including the UUID, across uncertain retries.
    const previouslyUncertain = first.current !== null;
    if (!first.current) {
      if (!copy && expiry.current && Date.parse(expiry.current) <= Date.now()) {
        setExpired(true);throw new ApiError("편집 기록이 만료되었습니다. 입력을 복사한 뒤 최신 원문을 다시 확인해 주세요.",409,"DRAFT_007");
      }
      const id = copy ? crypto.randomUUID() : (requestId.current ??= crypto.randomUUID());
      first.current = {kind:copy?"NEW":kind,copy,body:{...input,requestId:id,originalPostId:copy?null:originalId,basePostUpdatedAt:copy?null:session.basePostUpdatedAt}};
    }
    const attempt=first.current;
    try {
      const result=await createDraft(attempt.body,attempt.kind);
      requireActive();
      // Only this operation's acknowledged snapshot can be recorded as saved.
      lastSaved.current={title:attempt.body.title, content:attempt.body.content,categoryId:attempt.body.categoryId};
      first.current=null;setPendingFirst(false);
      setDraftId(result.draftId);setVersion(result.version);setKind(result.kind);
      if (attempt.copy) setOriginalId(null);
      setBlocked(null);setExpired(false);setComparison(null);
      return result;
    } catch(e) {
      if (!isUncertain(e) && !previouslyUncertain) {first.current=null;setPendingFirst(false);}
      else {setPendingFirst(true);}
      if (isUncertain(e)) setNotice("최초 저장 결과를 확인하지 못했습니다. 임시저장 버튼으로 같은 요청을 확인해 주세요.");
      throw e;
    }
  }
  async function reSave(id:number, v:number, input:DraftInput, targetKind:DraftKind) {
    if (lastSaved.current && sameDraftInput(lastSaved.current,input)) return v;
    try {
      const result=await updateDraft(id,input,v,targetKind);requireActive();
      lastSaved.current=input;setVersion(result.version);return result.version;
    } catch(e) {
      if (isUncertain(e)) setUncertain({kind:"update",input,version:v});
      throw e;
    }
  }
  async function save(input:DraftInput, publish=false, copy=false, invalidFollowup?:string|null) {
    if (lock.current || moving || !active() || uncertain || savedPostId !== null) return;
    if (blocked && (publish || !["POST_004","DRAFT_003","DRAFT_004"].includes(blocked))) return;
    if (pendingFirst && publish) return;
    lock.current=true;setBusy(copy?"copy":publish?"publish":"save");setNotice("");
    try {
      let id = draftId, v = version, currentKind = kind;
      const copyAttempt = first.current?.copy ?? copy;
      if (copyAttempt || (id === null && (!publish || (session.mode==="ai" && kind==="EDIT")))) {
        const created=await firstSave(input, copyAttempt);
        id=created.draftId;v=created.version;currentKind=created.kind;
        if (invalidFollowup) {setNotice("최초 저장을 확인했습니다. 현재 변경분은 아직 저장되지 않았습니다. "+invalidFollowup);return;}
        // A retry may have newer input. Save that separately with the returned version.
        v=await reSave(id,v,input,currentKind);
      } else if (id !== null) {
        if (!validVersion(v)) throw new Error("초안 버전을 확인하지 못했습니다.");
        v=await reSave(id,v,input,currentKind);
      }
      if (!publish) {
        if (id === null) throw new Error("초안 번호를 확인하지 못했습니다.");
        setNotice(DRAFT_SAVED_NOTICE);moveToDraft(id);return;
      }
      requireActive();
      if (id !== null) {
        if (!validVersion(v)) throw new Error("초안 버전을 확인하지 못했습니다.");
        try {const result=await publishDraft(id,v);requireActive();moveToPost(result.postId);}
        catch(e){if(isUncertain(e))setUncertain({kind:"publish",input,version:v});throw e;}
      } else {
        if (input.categoryId===null) throw new Error("카테고리를 선택해 주세요.");
        const body={...input,categoryId:input.categoryId};
        try {
          const result=session.mode==="post" && originalId!==null && validVersion(session.postVersion)
            ? await updatePost(originalId,{...body,version:session.postVersion})
            : session.kind==="NEW" ? await createPost(body) : null;
          requireActive();if(!result)throw new Error("원문 버전을 확인하지 못했습니다.");moveToPost(result.id);
        } catch(e){if(isUncertain(e))setUncertain({kind:"direct",input,version:session.postVersion});throw e;}
      }
    } catch(e) {
      if(active()){
        if(isUncertain(e) && first.current) setNotice("최초 저장 결과 미확인 — 같은 요청으로 다시 확인해 주세요.");
        else {setConflict(e);if(isUncertain(e))setNotice("서버 처리 결과를 확인하지 못했습니다. 서버 상태 확인을 눌러 주세요.");}
      }
    } finally {lock.current=false;if(active())setBusy(null);}
  }

  async function checkLatest() {
    if(lock.current || !active()) return;
    lock.current=true;setBusy("check");setNotice("");
    try {
      if (draftId !== null && (uncertain?.kind==="update" || uncertain?.kind==="publish" || blocked==="DRAFT_002" || blocked==="DRAFT_001")) {
        const latest=await getDraft(draftId);requireActive();
        setComparison({draft:latest});
        if (uncertain?.kind==="update" && latest.kind===kind && sameDraftInput(latest,uncertain.input) && validVersion(uncertain.version) && latest.version>=uncertain.version) {
          lastSaved.current={title:latest.title,content:latest.content,categoryId:latest.categoryId};
          setVersion(latest.version);setUncertain(null);setBlocked(null);setNotice("임시저장 결과를 확인했습니다. 현재 변경분이 있다면 다시 저장해 주세요.");
        } else if (uncertain?.kind==="publish") {
          setNotice("초안이 아직 목록에 있습니다. 최신 상태를 비교한 뒤 발행 여부를 확인해 주세요.");
        } else setNotice("최신 임시저장 글을 확인했습니다. 내용을 비교해 주세요.");
      } else if (originalId!==null) {
        const post=await getPost(originalId);requireActive();setComparison({post});setNotice("최신 원문을 확인했습니다. 현재 입력은 유지됩니다.");
      } else setNotice("내 임시저장 글과 내 게시글에서 처리 결과를 확인해 주세요.");
    } catch(e) {
      if(active()){
        if(uncertain?.kind==="publish" && (codeOf(e)==="DRAFT_001" || (e instanceof ApiError && e.status===404))) {
          if(originalId!==null) {
            try{const post=await getPost(originalId);requireActive();setComparison({post});}catch{/* list remains available */}
          }
          setNotice("초안이 더 이상 조회되지 않습니다. 내 게시글에서 발행 결과를 확인해 주세요. 중복 발행은 차단됩니다.");
        } else setNotice(errorText(e));
      }
    } finally {lock.current=false;if(active())setBusy(null);}
  }
  function acceptLatestDraft() {
    const latest=comparison?.draft;
    if(!latest || latest.draftId!==draftId || latest.kind!==kind || !active() || lock.current) return;
    // Explicit user choice: use the latest draft version, keep their working text.
    lastSaved.current={title:latest.title,content:latest.content,categoryId:latest.categoryId};
    setVersion(latest.version);setOriginalId(latest.originalPostId);setBlocked(null);setUncertain(null);setComparison(null);
    setNotice("최신 초안 버전을 적용했습니다. 현재 편집 내용을 확인한 후 다시 저장해 주세요.");
  }
  return {draftId,version,kind,originalId,busy,moving,savedPostId,pendingFirst,uncertain,blocked,comparison,expired,markEdited,save,checkLatest,acceptLatestDraft};
}
