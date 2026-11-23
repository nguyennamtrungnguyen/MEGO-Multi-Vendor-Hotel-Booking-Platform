/* eslint-disable react-refresh/only-export-components */
import React, { createContext, useContext, useEffect, useState, useMemo } from "react";
import { ThemeProvider as MuiThemeProvider } from "@mui/material/styles";
import CustomTheme from "../themes/CustomTheme";
import type { EventType, EventThemeConfig } from "../components/festival/festivalCalendar";
import {
  FESTIVAL_EVENTS,
  detectEventByDate,
  getDailyGreeting,
} from "../components/festival/festivalCalendar";

type Theme = "light" | "dark";

// Cấu hình sự kiện mặc định khi là ngày thường
const DEFAULT_EVENT = FESTIVAL_EVENTS.daily;

export interface ThemeContextValue {
  theme: Theme;
  toggleTheme: () => void;
  isDark: boolean;
  /** true khi ngày trên máy tính rơi vào dịp lễ hội thực tế */
  isFestival: boolean;
  toggleFestival?: () => void;
  currentEvent: EventThemeConfig;
  selectedEventId?: EventType | "auto";
  setEventMode?: (eventId: EventType | "auto") => void;
  dailyInfo: {
    greeting: string;
    icon: string;
  };
}

const ThemeContext = createContext<ThemeContextValue | undefined>(undefined);

export const ThemeProvider: React.FC<{ children: React.ReactNode }> = ({
  children,
}) => {
  // 1. Light / Dark Theme
  const [theme, setTheme] = useState<Theme>(() => {
    try {
      const saved = localStorage.getItem("mego-theme") as Theme | null;

      if (saved === "light" || saved === "dark") return saved;

      if (window.matchMedia("(prefers-color-scheme: dark)").matches) {
        return "dark";
      }
    } catch {
      // silent
    }

    return "light";
  });

  // 2. Đồng bộ thời gian thực theo máy tính (cập nhật mỗi 60 giây)
  const [currentDate, setCurrentDate] = useState<Date>(() => new Date());

  useEffect(() => {
    const timer = setInterval(() => {
      setCurrentDate(new Date());
    }, 60000);

    return () => clearInterval(timer);
  }, []);

  // 3. Tự động nhận diện sự kiện theo ngày hiện tại
  const detectedEvent = useMemo(
    () => detectEventByDate(currentDate),
    [currentDate]
  );

  const isFestival = detectedEvent !== null;
  const currentEvent = detectedEvent ?? DEFAULT_EVENT;

  // 4. Lời chào theo thời gian trong ngày (không hiển thị ngày tháng)
  const dailyInfo = useMemo(
    () => getDailyGreeting(currentDate),
    [currentDate]
  );

  // 5. Cập nhật DOM (classList và CSS variables)
  useEffect(() => {
    const root = document.documentElement;

    // A. Quản lý Dark / Light mode
    if (theme === "dark") {
      root.classList.add("dark");
      root.setAttribute("data-theme", "dark");
    } else {
      root.classList.remove("dark");
      root.setAttribute("data-theme", "light");
    }

    try {
      localStorage.setItem("mego-theme", theme);
    } catch {
      // silent
    }

    // B. Quản lý Festival mode theo ngày
    if (isFestival && detectedEvent) {
      root.classList.add("festival");

      // Xóa các class festival cũ
      Object.keys(FESTIVAL_EVENTS).forEach((key) => {
        root.classList.remove(`festival-${key}`);
      });

      root.classList.add(detectedEvent.themeClass);

      // Thiết lập biến màu động
      const colors = detectedEvent.colors;
      const isDarkActive = theme === "dark";

      root.style.setProperty(
        "--brand-primary",
        isDarkActive ? colors.primaryHover : colors.primary
      );
      root.style.setProperty("--brand-primary-hover", colors.primaryHover);
      root.style.setProperty("--brand-accent", colors.accent);
      root.style.setProperty("--brand-accent-hover", colors.accentHover);
      root.style.setProperty("--border-default", colors.borderColor);

      if (!isDarkActive) {
        root.style.setProperty("--bg-page", colors.bgPageLight);
        root.style.setProperty("--text-primary", colors.textPrimaryLight);
      } else {
        root.style.setProperty("--bg-page", colors.bgPageDark);
        root.style.setProperty("--text-primary", colors.textPrimaryDark);
      }
    } else {
      // Ngày thường: gỡ bỏ hoàn toàn class và biến festival
      root.classList.remove("festival");

      Object.keys(FESTIVAL_EVENTS).forEach((key) => {
        root.classList.remove(`festival-${key}`);
      });

      root.style.removeProperty("--brand-primary");
      root.style.removeProperty("--brand-primary-hover");
      root.style.removeProperty("--brand-accent");
      root.style.removeProperty("--brand-accent-hover");
      root.style.removeProperty("--bg-page");
      root.style.removeProperty("--text-primary");
      root.style.removeProperty("--border-default");
    }
  }, [theme, isFestival, detectedEvent]);

  // 6. Chuyển đổi Light / Dark
  const toggleTheme = () => {
    setTheme((prev) => (prev === "light" ? "dark" : "light"));
  };

  return (
    <ThemeContext.Provider
      value={{
        theme,
        toggleTheme,
        isDark: theme === "dark",
        isFestival,
        currentEvent,
        dailyInfo,
        selectedEventId: "auto",
      }}
    >
      <MuiThemeProvider theme={CustomTheme}>
        {children}
      </MuiThemeProvider>
    </ThemeContext.Provider>
  );
};

export const useTheme = (): ThemeContextValue => {
  const ctx = useContext(ThemeContext);

  if (!ctx) {
    throw new Error("useTheme must be used within ThemeProvider");
  }

  return ctx;
};

export default ThemeProvider;