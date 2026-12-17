import type { Metadata } from "next";
import { Suspense } from "react";
import { Geist, Geist_Mono } from "next/font/google";
import "./globals.css";
import { SiteHeader } from "@/components/site-header";
import { AuthProvider } from "@/components/auth-context";
import { FloatingChat } from "@/components/floating-chat";

const geistSans = Geist({
  variable: "--font-geist-sans",
  subsets: ["latin"],
});

const geistMono = Geist_Mono({
  variable: "--font-geist-mono",
  subsets: ["latin"],
});

export const metadata: Metadata = {
  title: "Spring AI | 공식 문서, AI로 더 빠르게",
  description: "궁금한 Spring 기능을 질문하고, 공식 문서를 기반으로 요약된 기술 글을 확인하세요.",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html
      lang="ko"
      className={`${geistSans.variable} ${geistMono.variable} h-full antialiased`}
    >
      <body className="min-h-full flex flex-col"><AuthProvider><Suspense fallback={null}><SiteHeader /></Suspense>{children}<Suspense fallback={null}><FloatingChat /></Suspense></AuthProvider></body>
    </html>
  );
}
