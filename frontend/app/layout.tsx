import "./globals.css";
import Providers from "./providers";
import ThemeToggle from "@/components/ThemeToggle";
import type { ReactNode } from "react";

export const metadata = { title: "CRAWLING-SAAS", description: "UI-02 Crawl + STT" };

export default function RootLayout({ children }: { children: ReactNode }) {
  return (
    <html lang="ko">
      <body suppressHydrationWarning>
        <div className="mx-auto max-w-7xl p-6" style={{background: 'var(--bg)', minHeight: '100vh'}}>
          <header className="mb-8 premium-card">
            <div className="flex items-center justify-between">
              <h1 className="text-3xl font-bold text-gradient">💻 CRAWLING-SAAS</h1>
              <div className="flex items-center gap-4">
                <nav className="flex gap-3">
                  <a className="premium-btn premium-btn-ghost" href="/">🏠 대시보드</a>
                  <a className="premium-btn premium-btn-ghost" href="/integrations">🔌 API 등록</a>
                  <a className="premium-btn premium-btn-ghost" href="/automation">🤖 Reddit</a>
                  <a className="premium-btn premium-btn-ghost" href="/crawl">🕷️ 크롤링</a>
                  <a className="premium-btn premium-btn-ghost" href="/publish">📺 업로드</a>
                </nav>
                <ThemeToggle />
              </div>
            </div>
          </header>
          <Providers>{children}</Providers>
        </div>
      </body>
    </html>
  );
}