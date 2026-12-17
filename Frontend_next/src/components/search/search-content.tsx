"use client";
import { type ReactNode } from "react";
import { useSearch } from "./search-context";
import { SearchResults } from "./search-results";
export function SearchContent({children}:{children:ReactNode}){
 const {open,keyword}=useSearch();const active=open&&!!keyword.trim();
 return <><div hidden={active} style={{display:active?"none":"contents"}}>{children}</div>{active&&<SearchResults key={keyword.trim()} keyword={keyword.trim()}/>}</>;
}
