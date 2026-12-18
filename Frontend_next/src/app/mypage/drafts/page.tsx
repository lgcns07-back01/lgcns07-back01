"use client";
import Link from 'next/link';
import { FileClock, Trash2, AlertCircle, RefreshCw } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { useAuth } from '@/components/auth-context';
import { listDrafts, deleteDraft, getDraft, type DraftSummary, draftUrl } from '@/lib/drafts';
import {ApiError,isUncertain} from "@/lib/edit-api";
export default function DraftPage() {
  const {user, loadingUser} = useAuth();
  return loadingUser ? <main className="p-10 text-center">회원 정보 확인 중…</main> : !user ? <main className="p-10 text-center">로그인이 필요합니다.</main> : <DraftList key={user.id}/>;
}
function DraftList() {
  const [page,setPage] = useState(0);
  const [total,setTotal] = useState(0);
  const [pages,setPages] = useState(0);
  const [items,setItems] = useState<DraftSummary[]>([]);
  const [loading,setLoading] = useState(true);
  const [error,setError] = useState('');
  const [retry,setRetry] = useState(0);
  const [deleteError,setDeleteError] = useState('');
  const [target,setTarget] = useState<DraftSummary|null>(null);
  const [busy,setBusy] = useState(false);
  const lock = useRef(false);
  useEffect(() => {
    const c = new AbortController();
    listDrafts(page,c.signal).then(list => {if (!c.signal.aborted) {setItems(list.content);setTotal(list.totalElements);setPages(list.totalPages);}}).catch(e=>{if(!c.signal.aborted)setError(e.message);}).finally(()=>{if(!c.signal.aborted)setLoading(false);});
    return ()=>c.abort();
  },[retry,page]);
  useEffect(()=>{const close=(e:KeyboardEvent)=>{if(e.key==='Escape'&&!lock.current)setTarget(null);};window.addEventListener('keydown',close);return()=>window.removeEventListener('keydown',close);},[]);
  function reload(){setLoading(true);setError('');setRetry(n=>n+1);}
  function changePage(next:number){setLoading(true);setError('');setPage(next);}
  async function remove(){
    if(!target||lock.current)return;
    lock.current=true;setBusy(true);setDeleteError('');
    const refresh=()=>{if(items.length===1&&page>0)changePage(page-1);else reload();setTarget(null);};
    try{await deleteDraft(target.draftId,target.version);refresh();}
    catch(e){
      if(isUncertain(e)){
        try{
          const latest=await getDraft(target.draftId);
          setTarget(latest);reload();
          setDeleteError("삭제 결과를 확인하지 못했습니다. 최신 초안을 확인했습니다. 삭제하려면 다시 선택해 주세요.");
        }catch(check){
          if(check instanceof ApiError && check.status===404){refresh();window.dispatchEvent(new Event("drafts:changed"));}
          else setDeleteError("삭제 결과를 확인하지 못했습니다. 목록을 다시 확인해 주세요.");
        }
      }else{
        if(e instanceof ApiError && (e.code==="DRAFT_002"||e.code==="DRAFT_001"))reload();
        setDeleteError(e instanceof Error?e.message:'삭제에 실패했습니다.');
      }
    }finally{lock.current=false;setBusy(false);}
  }
  return <main className="mx-auto w-full max-w-4xl px-6 py-10">
    <h1 className="flex items-center gap-3 text-3xl font-bold text-gray-900"><FileClock className="text-emerald-700"/>임시저장 글</h1>
    {loading ? (
      <p role="status" className="py-16 text-center text-gray-500">불러오는 중…</p>
    ) : error && !target ? (
      <div role="alert" className="mt-8 flex flex-col items-center gap-3 rounded-xl border border-gray-200 px-6 py-12 text-center">
        <AlertCircle size={28} className="text-red-600"/>
        <p className="font-medium text-gray-900">임시저장 글을 불러오지 못했습니다.</p>
        <p className="text-sm text-gray-500">{error}</p>
        <button type="button" onClick={reload} className="mt-2 inline-flex items-center gap-2 rounded-lg border border-gray-300 px-4 py-2 text-sm hover:bg-gray-50"><RefreshCw size={15}/>다시 시도</button>
      </div>
    ) : (
      <>
        <p className="mb-3 mt-8 text-sm text-gray-500">전체 {total}개</p>
        {items.length === 0 ? (
          <div className="flex flex-col items-center gap-3 border-t border-gray-200 px-4 py-16 text-center">
            <FileClock size={36} strokeWidth={1.5} className="text-gray-400"/>
            <p className="font-medium text-gray-700">임시저장한 글이 없습니다.</p>
            <p className="text-sm text-gray-500">작성 중인 글을 임시저장하면 여기에 표시됩니다.</p>
          </div>
        ) : (
          <ul className="divide-y divide-gray-200 border-y border-gray-200">{items.map(d=><li key={d.draftId} className="flex flex-wrap items-center gap-3 px-3 py-5"><div className="min-w-0 flex-1"><p className="text-xs text-emerald-700">{d.kind === 'EDIT' ? (d.originalPostId === null ? '원문이 삭제된 수정안' : `${d.originalPostId}번 게시글 수정`) : '신규 작성'}</p><h2 className="mt-1 break-words font-medium">{d.title?.trim()||'제목 없음'}</h2><p className="mt-1 text-sm text-gray-500">{d.updatedAt?.replace('T',' ').slice(0,16)}</p></div><Link className="rounded-md border border-gray-300 px-3 py-2 text-sm" href={draftUrl(d.draftId)}>이어쓰기</Link><button type="button" aria-label="임시저장 글 삭제" onClick={()=>{setDeleteError('');setTarget(d);}} className="rounded-md p-2 text-red-600 hover:bg-red-50"><Trash2 size={18}/></button></li>)}</ul>
        )}
        {pages > 1 && <nav aria-label="임시저장 목록 페이지" className="mt-6 flex items-center justify-center gap-4 text-sm"><button type="button" disabled={page===0} onClick={()=>changePage(page-1)} className="rounded-md border border-gray-200 px-3 py-2 hover:bg-gray-50 disabled:cursor-not-allowed disabled:opacity-40">이전</button><span>{page+1} / {pages}</span><button type="button" disabled={page+1>=pages} onClick={()=>changePage(page+1)} className="rounded-md border border-gray-200 px-3 py-2 hover:bg-gray-50 disabled:cursor-not-allowed disabled:opacity-40">다음</button></nav>}
      </>
    )}
    {target&&<div className="fixed inset-0 z-[100] grid place-items-center bg-black/30 p-4" onClick={()=>{if(!busy)setTarget(null);}}><section role="dialog" aria-modal="true" aria-labelledby="draft-delete-title" className="w-full max-w-sm rounded-xl bg-white p-6 shadow-xl" onClick={e=>e.stopPropagation()}><h2 id="draft-delete-title" className="text-lg font-bold">임시저장 글 삭제</h2><p className="my-4 break-words text-sm">&apos;{target.title?.trim()||'제목 없음'}&apos; 글을 삭제하시겠습니까?</p>{deleteError&&<p role="alert" className="mb-3 text-sm text-red-700">{deleteError}</p>}<div className="flex justify-end gap-2"><button autoFocus disabled={busy} onClick={()=>setTarget(null)} className="rounded-md border px-4 py-2">취소</button><button disabled={busy} onClick={remove} className="rounded-md bg-red-600 px-4 py-2 text-white">{busy?'삭제 중…':'삭제'}</button></div></section></div>}
  </main>;
}
