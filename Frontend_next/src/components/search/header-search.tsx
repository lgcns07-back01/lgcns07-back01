"use client";
import { Search, X } from "lucide-react";
import { useEffect, useRef } from "react";
import { useSearch } from "./search-context";
import styles from "./search.module.css";
export function HeaderSearch(){
 const {open,setOpen,keyword,setKeyword,close}=useSearch();
 const input=useRef<HTMLInputElement>(null);
 useEffect(()=>{if(open) input.current?.focus();},[open]);
 useEffect(()=>{if(!open)return;const handler=(e:KeyboardEvent)=>{if(e.key==="Escape")close();};document.addEventListener("keydown",handler);return()=>document.removeEventListener("keydown",handler);},[open,close]);
 return <div className={`${styles.search} ${open?styles.expanded:""}`} role="search">
 <div className={styles.inputWrap}><input ref={input} tabIndex={open?0:-1} aria-hidden={!open} aria-label="게시글 검색" placeholder="게시글 검색" value={keyword} onChange={e=>setKeyword(e.target.value)}/></div>
 <button type="button" className={styles.iconButton} aria-label={open?"검색 닫기":"게시글 검색"} aria-expanded={open} onClick={()=>open?close():setOpen(true)}>{open?<X size={21}/>:<Search size={21}/>}</button></div>;
}
