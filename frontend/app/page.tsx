export default function Page() {
  return (
    <main className="space-y-6">
      <div className="toss-card">
        <h2 className="text-2xl font-bold mb-6" style={{color: 'var(--text)'}}>대시보드</h2>
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          <a href="/integrations" className="toss-btn toss-btn-primary text-center block min-h-[80px] flex items-center justify-center">
            <div>
              <div className="text-lg font-bold">🔌 API 등록</div>
              <div className="text-sm opacity-80">외부 서비스 연동</div>
            </div>
          </a>
          
          <a href="/automation" className="toss-btn toss-btn-primary text-center block min-h-[80px] flex items-center justify-center">
            <div>
              <div className="text-lg font-bold">🤖 Reddit 자동화</div>
              <div className="text-sm opacity-80">UI-01</div>
            </div>
          </a>
          
          <a href="/crawl" className="toss-btn toss-btn-primary text-center block min-h-[80px] flex items-center justify-center">
            <div>
              <div className="text-lg font-bold">🕷️ 크롤링</div>
              <div className="text-sm opacity-80">UI-02</div>
            </div>
          </a>
          
          <a href="/videos" className="toss-btn toss-btn-primary text-center block min-h-[80px] flex items-center justify-center">
            <div>
              <div className="text-lg font-bold">📁 비디오 라이브러리</div>
              <div className="text-sm opacity-80">UI-03</div>
            </div>
          </a>
          
          <a href="/scripts" className="toss-btn toss-btn-primary text-center block min-h-[80px] flex items-center justify-center">
            <div>
              <div className="text-lg font-bold">🎙️ 대사 자동화</div>
              <div className="text-sm opacity-80">UI-04</div>
            </div>
          </a>
          
          <a href="/templates" className="toss-btn toss-btn-primary text-center block min-h-[80px] flex items-center justify-center">
            <div>
              <div className="text-lg font-bold">🎨 편집 템플릿</div>
              <div className="text-sm opacity-80">UI-05</div>
            </div>
          </a>
          
          <a href="/finals" className="toss-btn toss-btn-primary text-center block min-h-[80px] flex items-center justify-center">
            <div>
              <div className="text-lg font-bold">✅ 완료 영상 관리</div>
              <div className="text-sm opacity-80">UI-06</div>
            </div>
          </a>
          
          <a href="/publish" className="toss-btn toss-btn-primary text-center block min-h-[80px] flex items-center justify-center">
            <div>
              <div className="text-lg font-bold">📺 유튜브 자동 업로드</div>
              <div className="text-sm opacity-80">UI-07</div>
            </div>
          </a>
          
          <a href="/schedules" className="toss-btn toss-btn-primary text-center block min-h-[80px] flex items-center justify-center">
            <div>
              <div className="text-lg font-bold">⏰ 스케줄 관리</div>
              <div className="text-sm opacity-80">UI-10</div>
            </div>
          </a>
        </div>
      </div>
    </main>
  );
}