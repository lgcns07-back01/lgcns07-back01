"use client";
import { ArrowRight, CodeXml, MessageCircle } from "lucide-react";
import { useEffect, useState } from "react";
import Link from "next/link";
import { useAuth } from "./auth-context";
import styles from "./latest-posts.module.css";
type Post = { id:number; title:string; author:{id:number;nickname:string}; category:{id:number;name:string}; commentCount:number; createdAt:string; updatedAt:string };
const colors = ['#24543a','#354b69','#554368','#28565c','#3e505e','#704c38'];
function color(id:number) { return colors[((id-1)%colors.length+colors.length)%colors.length]; }
export function LatestPosts() {
 const { user, loadingUser } = useAuth();
 const [posts,setPosts]=useState<Post[]>([]);
 const [status,setStatus]=useState<'loading'|'ready'|'error'>('loading');
 const [retry,setRetry]=useState(0);
 useEffect(()=>{
  if (loadingUser) return;
  const controller=new AbortController();
  const base=process.env.NEXT_PUBLIC_API_BASE_URL || process.env.NEXT_PUBLIC_AUTH_API_URL;
  setStatus('loading');
  (async()=>{try {
   if(!base) throw new Error('Missing API URL');
   const token=user ? sessionStorage.getItem('accessToken') : null;
   const res=await fetch(`${base.replace(/\/$/,'')}/api/posts?page=0&size=12&sort=createdAt,desc`,{signal:controller.signal,headers:token?{Authorization:`Bearer ${token}`}:{}});
   if(!res.ok) throw new Error('Request failed');
   const result=await res.json();
   if(!Array.isArray(result?.data?.content)) throw new Error('Invalid response');
   if(!controller.signal.aborted){setPosts(result.data.content.slice(0,12));setStatus('ready');}
  }catch{if(!controller.signal.aborted)setStatus('error');}})();
  return ()=>controller.abort();
 },[retry,user,loadingUser]);
 return <section className={styles.section} aria-labelledby="latest-title"><div className={styles.heading}><h2 id="latest-title">최신 게시글</h2><Link href="/posts">전체보기 <ArrowRight size={16} strokeWidth={1.75} aria-hidden="true" /></Link></div>
 {status==='loading'?<p role="status">게시글을 불러오는 중입니다.</p>:status==='error'?<p role="alert">게시글을 불러오지 못했습니다. <button onClick={()=>setRetry(n=>n+1)}>다시 시도</button></p>:posts.length===0?<p>등록된 게시글이 없습니다.</p>:<div className={styles.grid}>{posts.map(p=><Link key={p.id} href={`/posts/${p.id}`} className={styles.card}><div className={styles.thumbnail} style={{backgroundColor:color(p.category.id)}} aria-hidden="true"><span className={styles.category}>{p.category.name}</span><span className={styles.coverTitle}>{p.title}</span><span className={styles.code}><CodeXml size={22} strokeWidth={1.75} aria-hidden="true" /></span></div><div className={styles.body}><h3>{p.title}</h3><span>{p.author.nickname}</span><div className={styles.meta}><time dateTime={p.createdAt}>{p.createdAt.slice(0,10).replaceAll('-','.')}</time><span className={styles.commentCount} aria-label={`댓글 ${p.commentCount}개` }><MessageCircle size={16} strokeWidth={1.75} aria-hidden="true" />{p.commentCount}</span></div></div></Link>)}</div>}</section>;
}
