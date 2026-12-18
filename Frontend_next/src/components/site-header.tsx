"use client";
import { ChevronDown, CircleUserRound, FileText, FileClock, LogOut, Mail, Settings } from "lucide-react";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { Suspense, useEffect, useRef, useState } from "react";
import { Noto_Sans_KR } from "next/font/google";
import styles from "./site-header.module.css";
import { CategorySettingsModal } from "./category-settings-modal";
import { LoginModal } from "./login-modal";
import { useAuth } from "./auth-context";
import { HeaderSearch } from "./search/header-search";
import { useSearch } from "./search/search-context";

import { listDrafts, DRAFTS_CHANGED } from "@/lib/drafts";

const headerFont = Noto_Sans_KR({ subsets: ["latin"], weight: ["400", "500", "700"], display: "swap" });

export function SiteHeader() {
  const router = useRouter();
  const pathname = usePathname();
  const { close: closeSearch } = useSearch();
  useEffect(() => { closeSearch(); }, [pathname, closeSearch]);
  const { user, loadingUser, onLogin, logout: clearAuth } = useAuth();
  const [menuOpen, setMenuOpen] = useState(false);
  const menuRef = useRef<HTMLDivElement>(null);
  const [loginOpen, setLoginOpen] = useState(false);
  useEffect(() => {
    function requestLogin() {
      if (!user && !loadingUser) setLoginOpen(true);
    }
    window.addEventListener("auth:request-login", requestLogin);
    return () => window.removeEventListener("auth:request-login", requestLogin);
  }, [user, loadingUser]);
  const [categoryOpen, setCategoryOpen] = useState(false);
  const [draftCountResult, setDraftCountResult] = useState<{userId:number; count:number | null} | null>(null);
  const draftCount = draftCountResult?.userId === user?.id ? draftCountResult?.count : null;
  useEffect(() => {
    if (!user) return;
    const userId = user.id;
    let controller: AbortController | undefined;
    const refresh = () => {
      controller?.abort();
      const current = new AbortController(); controller = current;
      listDrafts(0, current.signal).then(list => { if (!current.signal.aborted) setDraftCountResult({userId, count:list.totalElements}); }).catch(() => { if (!current.signal.aborted) setDraftCountResult({userId, count:null}); });
    };
    refresh(); window.addEventListener(DRAFTS_CHANGED, refresh);
    return () => { controller?.abort(); window.removeEventListener(DRAFTS_CHANGED, refresh); };
  }, [user, menuOpen, pathname]);
  const isAdmin = user?.isAdmin === true;

  useEffect(() => {
    if (!menuOpen) return;
    const closeOutside = (event: PointerEvent) => {
      if (!menuRef.current?.contains(event.target as Node)) setMenuOpen(false);
    };
    const closeEscape = (event: KeyboardEvent) => {
      if (event.key === "Escape") setMenuOpen(false);
    };
    document.addEventListener("pointerdown", closeOutside);
    document.addEventListener("keydown", closeEscape);
    return () => {
      document.removeEventListener("pointerdown", closeOutside);
      document.removeEventListener("keydown", closeEscape);
    };
  }, [menuOpen]);

  function logout() {
    setCategoryOpen(false);
    setDraftCountResult(null);
    clearAuth();
    setMenuOpen(false);
    if (pathname.startsWith("/mypage/")) router.replace("/posts");
  }

  return (
    <header className={`${styles.header} ${headerFont.className}`}>
      <div className={styles.inner}>
        <Link href="/" onClick={closeSearch} className={styles.logo} aria-label="Spring AI 홈">
          <svg viewBox="0 0 48 48" width="42" height="42" style={{ flexShrink: 0 }} aria-hidden="true">
            <circle cx="24" cy="24" r="22" fill="#e8f5e9" />
            <path d="M10 29C7 13 28 17 36 8C44 32 27 43 13 32M9 37C17 26 25 26 33 17" fill="#35934c" stroke="#35934c" strokeWidth="2" strokeLinecap="round" />
            <path d="M13 32Q24 26 33 17" fill="none" stroke="#e8f5e9" strokeWidth="2" />
          </svg>
          <span className={styles.logoText}><span className={styles.brand}>Spring AI</span><span className={styles.tagline}>Tech Blog</span></span>
        </Link>
        <nav className={styles.nav} aria-label="주 메뉴">
          <Suspense fallback={<Link href="/posts">게시글</Link>}>
            <PostsNavLink />
          </Suspense>
        </nav>
        <div className={styles.actions}>
          <HeaderSearch />
          <div className={styles.authSlot}>
          {user ? <>
            <Link className={styles.writeButton} href="/posts/new" onClick={closeSearch}>새 글 작성</Link>
            <div className={styles.userMenu} ref={menuRef}>
              <button type="button" className={styles.userTrigger} title={`${user.nickname} 님`} aria-haspopup="menu" aria-expanded={menuOpen} onClick={() => setMenuOpen((open) => !open)}><CircleUserRound size={19} strokeWidth={1.75} aria-hidden="true" /><span className={styles.nickname}>{user.nickname} 님</span><span className={styles.chevron} aria-hidden="true"><ChevronDown size={16} strokeWidth={1.75} aria-hidden="true" /></span></button>
              {menuOpen && <div className={styles.dropdown} role="menu"><div role="presentation" style={{ display: "flex", alignItems: "center", gap: 8, padding: "10px 12px", borderBottom: "1px solid #e5e7eb", color: "#6b7280", fontSize: 12 }}><Mail size={16} strokeWidth={1.75} aria-hidden="true" style={{ flexShrink: 0 }} /><span title={user.email} style={{ overflowWrap: "anywhere", minWidth: 0 }}>{user.email}</span></div><Link href="/mypage/posts" role="menuitem" onClick={() => {setMenuOpen(false);closeSearch();}}><FileText size={16} strokeWidth={1.75} aria-hidden="true" />내 게시글</Link><Link href="/mypage/drafts" role="menuitem" onClick={() => {setMenuOpen(false);closeSearch();}}><FileClock size={16} strokeWidth={1.75} aria-hidden="true" />임시저장 글 ({draftCount ?? "–"}개)</Link>{isAdmin && <>
                <div className={styles.menuDivider} role="separator" />
                <div className={styles.adminMenuLabel} role="presentation">관리자</div>
                <button type="button" role="menuitem" onClick={() => { setMenuOpen(false); setCategoryOpen(true); }}><Settings size={16} strokeWidth={1.75} aria-hidden="true" />카테고리 설정</button>
                <div className={styles.menuDivider} role="separator" />
              </>}<button type="button" role="menuitem" onClick={logout}><LogOut size={16} strokeWidth={1.75} aria-hidden="true" />로그아웃</button></div>}
            </div>
          </> : loadingUser ? <span className={styles.authPlaceholder} role="status" aria-label="회원 정보 조회 중"><span/><span/></span> : <>
            <button type="button" className={styles.primary} onClick={() => setLoginOpen(true)} aria-haspopup="dialog" aria-expanded={loginOpen}>로그인</button>
          </>}
          </div>
        </div>
      </div>
      {isAdmin && categoryOpen && <CategorySettingsModal onClose={() => setCategoryOpen(false)} />}
      {loginOpen && <LoginModal onClose={() => setLoginOpen(false)} onLogin={onLogin} />}
    </header>
  );
}

// "게시글" 메뉴: 지금 주소가 게시글 화면이면 "여기 있어요" 표시
// 주소(usePathname)를 읽는 부분만 따로 떼서 Suspense 안에 둬요 (Next 16 빌드 규칙)
function PostsNavLink() {
  const {close} = useSearch();
  const pathname = usePathname();
  const active = pathname === "/" || pathname.startsWith("/posts");

  return (
    <Link href="/posts" onClick={close} aria-current={active ? "page" : undefined}>
      게시글
    </Link>
  );
}




