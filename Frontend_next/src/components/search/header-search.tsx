"use client";
import { Search } from "lucide-react";
import { useRef } from "react";
import { useSearch } from "./search-context";
import styles from "./search.module.css";
export function HeaderSearch(){
 const {keyword,setKeyword,close}=useSearch();
 const input=useRef<HTMLInputElement>(null);
 return <form className={styles.search} role="search" onSubmit={e=>{e.preventDefault();input.current?.focus();}}>
 <div className={styles.inputWrap}><input ref={input} aria-label="게시글 검색" placeholder="게시글 검색" value={keyword} onChange={e=>setKeyword(e.target.value)} onKeyDown={e=>{if(e.key==="Escape"){e.preventDefault();close();}}}/></div>
 <button type="submit" className={styles.iconButton} aria-label="게시글 검색"><Search size={21}/></button></form>;
}
