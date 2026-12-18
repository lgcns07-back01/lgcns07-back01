"use client";

import { useState } from "react";
import { Sparkles } from "lucide-react";
import { useAuth } from "./auth-context";
import { requestPostSummary } from "./floating-chat";

export function PostAiSummary({postId}:{postId:number}) {
  const {user,loadingUser}=useAuth();
  const [notice,setNotice]=useState("");
  function summarize() {
    setNotice("");
    if(loadingUser)return;
    if(!user) {
      window.dispatchEvent(new Event("auth:request-login"));
      return;
    }
    if(!requestPostSummary(postId))setNotice("챗봇을 준비 중입니다. 잠시 후 다시 시도해 주세요.");
  }
  return (
    <div className="flex max-w-full shrink-0 flex-col items-end gap-1">
      <button type="button" disabled={loadingUser} onClick={summarize}
        className="inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-1.5 text-sm font-medium text-emerald-700 transition-colors hover:bg-emerald-100 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-emerald-600 disabled:cursor-not-allowed disabled:opacity-50">
        <Sparkles size={16} aria-hidden="true"/> AI 요약
      </button>
      {notice&&<p role="status" className="max-w-48 text-right text-xs text-gray-500">{notice}</p>}
    </div>
  );
}
