"use client";
import { createContext, useContext, useState, useCallback, type ReactNode } from "react";
const SearchContext = createContext<{open:boolean; setOpen:(v:boolean)=>void; keyword:string; setKeyword:(v:string)=>void; close:()=>void} | null>(null);
export function SearchProvider({children}:{children:ReactNode}) {
  const [open,setOpen] = useState(false);
  const [keyword,setKeyword] = useState("");
  const close = useCallback(()=>{setOpen(false);setKeyword("");},[]);
  return <SearchContext.Provider value={{open,setOpen,keyword,setKeyword,close}}>{children}</SearchContext.Provider>;
}
export function useSearch(){const value=useContext(SearchContext);if(!value) throw new Error("SearchProvider required");return value;}
