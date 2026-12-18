"use client";

import { useEffect, useRef, useState, type FormEvent } from "react";
import { X, Trash2 } from "lucide-react";
import styles from "./category-settings-modal.module.css";

type Category = { id: number; name: string; postCount?: number };
const base = (process.env.NEXT_PUBLIC_API_BASE_URL || process.env.NEXT_PUBLIC_AUTH_API_URL || "").replace(/\/$/, "");

async function request(method: "GET" | "POST" | "DELETE", signal: AbortSignal, name?: string, categoryId?: number) {
  const token = sessionStorage.getItem("accessToken");
  if (method !== "GET" && !token) throw new Error("로그인이 필요합니다.");
  const response = await fetch(`${base}/api/categories${method === "DELETE" ? `/${categoryId}` : ""}`, {
    method, signal, cache: "no-store",
    headers: method === "GET" ? {} : { Authorization: `Bearer ${token}`, ...(method === "POST" ? { "Content-Type": "application/json" } : {}) },
    body: method === "POST" ? JSON.stringify({ name }) : undefined,
  });
  const result = await response.json().catch(() => null);
  if (!response.ok) throw new Error(result?.message || `요청에 실패했습니다. (${response.status})`);
  return result?.data;
}

export function CategorySettingsModal({ onClose }: { onClose: () => void }) {
  const dialog = useRef<HTMLDialogElement>(null);
  const controller = useRef<AbortController | null>(null);
  const saving = useRef(false);
  const backdrop = useRef(false);
  const [categories, setCategories] = useState<Category[]>([]);
  const [pendingDelete, setPendingDelete] = useState<Category | null>(null);
  const [deleting, setDeleting] = useState<number | null>(null);
  const [name, setName] = useState("");
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [listError, setListError] = useState("");
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  function load(signal: AbortSignal) {
    return request("GET", signal).then(data => {
      if (!Array.isArray(data)) throw new Error("카테고리 응답 형식이 올바르지 않습니다.");
      if (!signal.aborted) setCategories(data);
    }).catch(e => {
      if (!signal.aborted) setListError(e instanceof TypeError ? "서버에 연결할 수 없습니다." : e instanceof Error ? e.message : "목록 조회에 실패했습니다.");
    }).finally(() => { if (!signal.aborted) setLoading(false); });
  }

  function reload(signal: AbortSignal) {
    setLoading(true); setListError("");
    return load(signal);
  }

  useEffect(() => {
    const el = dialog.current;
    const previous = document.activeElement;
    const overflow = document.body.style.overflow;
    const abort = new AbortController();
    controller.current = abort;
    el?.showModal(); document.body.style.overflow = "hidden";
    void load(abort.signal);
    return () => { abort.abort(); el?.close(); document.body.style.overflow = overflow; if (previous instanceof HTMLElement) previous.focus(); };
  }, []);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const value = name.trim();
    const signal = controller.current?.signal;
    if (!signal || saving.current || !value || value.length > 30) return;
    saving.current = true; setSubmitting(true); setError(""); setNotice("");
    try {
      await request("POST", signal, value);
      if (signal.aborted) return;
      setName(""); setNotice("카테고리가 생성되었습니다.");
      await reload(signal);
    } catch (e) {
      if (!signal.aborted) setError(e instanceof TypeError ? "서버에 연결할 수 없습니다." : e instanceof Error ? e.message : "카테고리 생성에 실패했습니다.");
    } finally { saving.current = false; if (!signal.aborted) setSubmitting(false); }
  }

  async function remove(category: Category) {
    const signal = controller.current?.signal;
    if (!signal || saving.current || loading) return;
    setPendingDelete(null);
    saving.current = true; setDeleting(category.id); setError(""); setNotice("");
    try {
      await request("DELETE", signal, undefined, category.id);
      if (signal.aborted) return;
      setCategories(previous => previous.filter(c => c.id !== category.id));
      setNotice("카테고리가 삭제되었습니다.");
      await reload(signal);
    } catch (e) {
      if (!signal.aborted) setError(e instanceof TypeError ? "서버에 연결할 수 없습니다." : e instanceof Error ? e.message : "카테고리 삭제에 실패했습니다.");
    } finally { saving.current = false; if (!signal.aborted) setDeleting(null); }
  }

  return <dialog ref={dialog} className={styles.dialog} aria-labelledby="category-settings-title"
    onCancel={e => { e.preventDefault(); if (!saving.current) { if (pendingDelete) setPendingDelete(null); else onClose(); } }}
    onPointerDown={e => { backdrop.current = e.target === e.currentTarget; }}
    onClick={e => { if (backdrop.current && e.target === e.currentTarget && !saving.current) { if (pendingDelete) setPendingDelete(null); else onClose(); } backdrop.current = false; }}>
    <section className={styles.card}>
      <div inert={pendingDelete !== null}>
      <button type="button" className={styles.close} aria-label="닫기" disabled={submitting || deleting !== null} onClick={onClose}><X size={20}/></button>
      <h2 id="category-settings-title">카테고리 관리</h2>
      <form onSubmit={submit} className={styles.form}>
        <div className={styles.inputRow}>
          <input id="category-name" aria-label="새 카테고리 이름" autoFocus value={name} maxLength={30} required disabled={submitting || deleting !== null} onChange={e => { setName(e.target.value); setError(""); setNotice(""); }} placeholder="새 카테고리 이름"/>
          <button className={styles.submit} disabled={submitting || deleting !== null || !name.trim()} type="submit">{submitting ? "추가 중…" : "추가"}</button>
        </div>
        {name.length > 0 && <span className={styles.count}>{name.length}/30</span>}
        {error && <p role="alert" className={styles.error}>{error}</p>}
        {notice && <p role="status" className={styles.notice}>{notice}</p>}
      </form>
      <div className={styles.listSection}>
        <h3>등록된 카테고리 {!loading && !listError && <span>{categories.length}개</span>}</h3>
        {loading ? <p>불러오는 중…</p> : listError ? <p role="alert">{listError} <button type="button" onClick={() => { if (controller.current) void reload(controller.current.signal); }}>다시 시도</button></p> : categories.length ? <ul>{categories.map(c => <li key={c.id}><span>{c.name}</span><button type="button" className={styles.delete} aria-label={`${c.name} 삭제`} title={`${c.name} 삭제`} disabled={submitting || deleting !== null} onClick={() => setPendingDelete(c)}>{deleting === c.id ? "…" : <X size={14} aria-hidden="true"/>}</button></li>)}</ul> : <p>등록된 카테고리가 없습니다.</p>}
      </div>
      </div>
      {pendingDelete && <div className={styles.confirmOverlay}>
        <div className={styles.confirmCard} role="alertdialog" aria-modal="true" aria-labelledby="category-delete-title" aria-describedby="category-delete-description">
          <h3 id="category-delete-title"><Trash2 size={19}/> 카테고리 삭제</h3>
          <p id="category-delete-description">&apos;{pendingDelete.name}&apos; 카테고리를 삭제하시겠습니까?</p>
          <div className={styles.confirmActions}>
            <button type="button" ref={el => { el?.focus(); }} onClick={() => setPendingDelete(null)}>취소</button>
            <button type="button" className={styles.confirmDelete} onClick={() => void remove(pendingDelete)}>삭제</button>
          </div>
        </div>
      </div>}
    </section>
  </dialog>;
}
