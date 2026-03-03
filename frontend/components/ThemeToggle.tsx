"use client";
import { useState, useEffect } from "react";

export default function ThemeToggle() {
  const [theme, setTheme] = useState<"light" | "dark" | "system">("system");
  const [mounted, setMounted] = useState(false);

  // Hydration 이슈 방지
  useEffect(() => {
    setMounted(true);
    
    // 저장된 테마 설정 불러오기
    const savedTheme = localStorage.getItem("theme") as "light" | "dark" | "system" | null;
    if (savedTheme) {
      setTheme(savedTheme);
      applyTheme(savedTheme);
    } else {
      // 시스템 설정 확인
      const systemPrefersDark = window.matchMedia("(prefers-color-scheme: dark)").matches;
      const systemTheme = systemPrefersDark ? "dark" : "light";
      applyTheme("system");
      setTheme("system");
    }
  }, []);

  // 시스템 테마 변경 감지
  useEffect(() => {
    const mediaQuery = window.matchMedia("(prefers-color-scheme: dark)");
    
    const handleChange = () => {
      if (theme === "system") {
        applyTheme("system");
      }
    };

    mediaQuery.addEventListener("change", handleChange);
    return () => mediaQuery.removeEventListener("change", handleChange);
  }, [theme]);

  const applyTheme = (newTheme: "light" | "dark" | "system") => {
    const root = document.documentElement;
    
    if (newTheme === "system") {
      const systemPrefersDark = window.matchMedia("(prefers-color-scheme: dark)").matches;
      root.removeAttribute("data-theme");
      // 시스템 설정에 따라 자동으로 CSS가 적용됨
    } else {
      root.setAttribute("data-theme", newTheme);
    }
  };

  const toggleTheme = () => {
    let newTheme: "light" | "dark" | "system";
    
    if (theme === "light") {
      newTheme = "dark";
    } else if (theme === "dark") {
      newTheme = "system";
    } else {
      newTheme = "light";
    }
    
    setTheme(newTheme);
    applyTheme(newTheme);
    localStorage.setItem("theme", newTheme);
  };

  // 현재 실제 적용된 테마 확인 (시스템 모드일 때)
  const getCurrentTheme = () => {
    if (theme === "system") {
      return window.matchMedia("(prefers-color-scheme: dark)").matches ? "dark" : "light";
    }
    return theme;
  };

  const getIcon = () => {
    if (!mounted) return "🌙"; // 기본값
    
    if (theme === "system") {
      return "🔄";
    } else if (theme === "dark") {
      return "🌙";
    } else {
      return "☀️";
    }
  };

  const getTooltipText = () => {
    if (theme === "system") {
      return "시스템 설정 (현재: " + (getCurrentTheme() === "dark" ? "다크" : "라이트") + ")";
    } else if (theme === "dark") {
      return "다크 모드";
    } else {
      return "라이트 모드";
    }
  };

  if (!mounted) {
    return null; // 서버사이드 렌더링 시 아무것도 렌더링하지 않음
  }

  return (
    <div className="premium-tooltip">
      <button
        className="theme-toggle"
        onClick={toggleTheme}
        aria-label={`현재 테마: ${getTooltipText()}, 클릭하여 변경`}
        title={getTooltipText()}
      >
        <span style={{ display: "inline-block", transform: "scale(1.1)" }}>
          {getIcon()}
        </span>
      </button>
      <div className="premium-tooltip-content">
        {getTooltipText()}
      </div>
    </div>
  );
}