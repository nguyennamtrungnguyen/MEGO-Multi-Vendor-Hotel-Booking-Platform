export type SeasonalTheme = "normal" | "christmas" | "lunar-new-year" | "new-year";

const TET_DATES: Record<number, string> = {
  2024: "2024-02-10",
  2025: "2025-01-29",
  2026: "2026-02-17",
  2027: "2027-02-06",
};

const atLocalMidnight = (date: Date) =>
  new Date(date.getFullYear(), date.getMonth(), date.getDate());

const dateFromIso = (iso: string) => {
  const [year, month, day] = iso.split("-").map(Number);
  return new Date(year, month - 1, day);
};

const isWithin = (date: Date, start: Date, end: Date) =>
  date >= start && date <= end;

export const getSeasonalTheme = (now = new Date(), testDates = TET_DATES): SeasonalTheme => {
  if (typeof window !== "undefined") {
    const params = new URLSearchParams(window.location.search);
    const themeParam = params.get("theme")?.toLowerCase();
    if (themeParam === "christmas") return "christmas";
    if (themeParam === "lunar-new-year" || themeParam === "tet") return "lunar-new-year";
    if (themeParam === "newyear" || themeParam === "new-year") return "new-year";
    if (themeParam === "normal") return "normal";

    const saved = window.localStorage?.getItem("seasonalTheme")?.toLowerCase();
    if (saved === "christmas") return "christmas";
    if (saved === "lunar-new-year" || saved === "tet") return "lunar-new-year";
    if (saved === "new-year") return "new-year";
    if (saved === "normal") return "normal";
  }

  const date = atLocalMidnight(now);
  const month = date.getMonth();
  const day = date.getDate();

  const tetIso = testDates[date.getFullYear()];
  if (tetIso) {
    const tet = dateFromIso(tetIso);
    const tetStart = new Date(tet);
    tetStart.setDate(tetStart.getDate() - 7);
    const tetEnd = new Date(tet);
    tetEnd.setDate(tetEnd.getDate() + 7);
    if (isWithin(date, tetStart, tetEnd)) return "lunar-new-year";
  }

  if (month === 11 && day >= 20 && day <= 26) return "christmas";
  if ((month === 11 && day >= 27) || (month === 0 && day <= 7)) return "new-year";
  return "normal";
};
