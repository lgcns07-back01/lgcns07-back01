"use client";
import { createContext, useContext, useState, useCallback, type ReactNode } from "react";
const SearchContext = createContext<{keyword:string; setKeyword:(v:string)=>void; close:()=>void} | null>(null);
export function SearchProvider({children}:{children:ReactNode}) {
  const [keyword,setKeyword] = useState("");
  const close = useCallback(()=>{setKeyword("");},[]);
  return <SearchContext.Provider value={{keyword,setKeyword,close}}>{children}</SearchContext.Provider>;
}
export function useSearch(){const value=useContext(SearchContext);if(!value) throw new Error("SearchProvider required");return value;}
