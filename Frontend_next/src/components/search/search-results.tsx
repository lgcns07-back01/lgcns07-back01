"use client";
import Link from "next/link";
import { CodeXml, MessageCircle, ChevronLeft, ChevronRight } from "lucide-react";
import { useEffect, useState } from "react";
import type { PostSummary } from "@/types/post";
import type { PageResponse } from "@/types/api";
import { useSearch } from "./search-context";
import { thumbnailColors } from "@/lib/thumbnail-colors";
import styles from "./search.module.css";
export function SearchResults({keyword}:{keyword:string}){
 const {close}=useSearch();const [page,setPage]=useState(0);const [data,setData]=useState<PageResponse<PostSummary>|null>(null);const [error,setError]=useState<string | null>(null);const [retry,setRetry]=useState(0);const [loading,setLoading]=useState(true);
 useEffect(()=>{const controller=new AbortController();const timer=setTimeout(async()=>{try{
 const base=process.env.NEXT_PUBLIC_API_BASE_URL||process.env.NEXT_PUBLIC_AUTH_API_URL||"";
 const params=new URLSearchParams({keyword,page:String(page),size:"10"});const token=sessionStorage.getItem("accessToken");
 const response=await fetch(`${base.replace(/\/$/,"")}/api/posts?${params}`,{signal:controller.signal,cache:"no-store",headers:token?{Authorization:`Bearer ${token}`}:{}});
 const result=await response.json().catch(()=>null);
 if(!response.ok)throw new Error(typeof result?.message === "string" && result.message.trim() ? result.message : "검색 결과를 불러오지 못했습니다.");if(!Array.isArray(result?.data?.content)||typeof result.data.totalPages!=="number"||typeof result.data.totalElements!=="number")throw new Error("검색 응답 형식이 올바르지 않습니다.");if(!controller.signal.aborted)setData(result.data);
 }catch(err){if(!controller.signal.aborted)setError(err instanceof TypeError ? "서버에 연결할 수 없습니다. 잠시 후 다시 시도해 주세요." : err instanceof Error && err.message ? err.message : "검색 결과를 불러오지 못했습니다.");}finally{if(!controller.signal.aborted)setLoading(false);}},300);return()=>{clearTimeout(timer);controller.abort();};},[keyword,page,retry]);
 function move(p:number){setLoading(true);setError(null);setPage(p);}
 return <main className={styles.results}><h1>검색 결과</h1>{loading?<p role="status">검색 중…</p>:error?<p role="alert">{error} <button type="button" onClick={()=>{setError(null);setLoading(true);setRetry(n=>n+1);}}>다시 시도</button></p>:data&&<><p className={styles.count}>‘{keyword}’ 검색 결과 총 {data.totalElements.toLocaleString()}개</p>{!data.content.length?<p className={styles.empty}>검색 결과가 없습니다.</p>:<div className={styles.list}>{data.content.map(post=><Link key={post.id} href={`/posts/${post.id}`} onClick={close} className={styles.item}><div className={styles.thumbnail} style={thumbnailColors(post.category.name)}><span>{post.category.name}</span><strong>{post.title}</strong><CodeXml size={18}/></div><div className={styles.info}><span className={styles.category}>{post.category.name}</span><h2>{post.title}</h2><div className={styles.meta}>{post.author.nickname} · {post.createdAt.slice(0,10).replaceAll("-",".")} <span><MessageCircle size={15}/>{post.commentCount}</span></div></div></Link>)}</div>}{data.totalPages>1&&<nav className={styles.pagination} aria-label="검색 결과 페이지"><button disabled={data.first} onClick={()=>move(page-1)} aria-label="이전 페이지"><ChevronLeft size={19}/></button>{Array.from({length:Math.min(5,data.totalPages)},(_,i)=>Math.min(Math.max(0,page-2),Math.max(0,data.totalPages-5))+i).map(p=><button key={p} aria-current={p===page?"page":undefined} onClick={()=>{if(p!==page)move(p);}}>{p+1}</button>)}<button disabled={data.last} onClick={()=>move(page+1)} aria-label="다음 페이지"><ChevronRight size={19}/></button></nav>}</>}</main>;
}
