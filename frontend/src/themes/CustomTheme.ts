import { createTheme } from "@mui/material";

/**
 * MEGO LUXURY HOSPITALITY DESIGN TOKENS
 * Đồng bộ 1:1 với CSS Variables trong src/index.css
 */
export const MEGO_TOKENS = {
  colors: {
    primary: {
      main: "#0F223D",      // Deep Midnight Navy (Chủ đạo)
      light: "#1E3A5F",     // Hover / Interactive Navy
      dark: "#091526",      // Pressed / Deep Navy
      subtle: "#EDF2F8",    // Nền tint navy nhạt
      contrastText: "#FFFFFF",
    },
    accent: {
      main: "#B8935A",      // Warm Champagne Gold (Màu nhấn tiết chế)
      light: "#D4B483",     // Soft Champagne Gold
      dark: "#96733C",      // Deep Bronze Gold (AA contrast trên nền sáng)
      subtle: "#F9F4EB",    // Nền kem vàng nhạt cho badge/nhãn VIP
      border: "#E6D5B8",
      contrastText: "#FFFFFF",
    },
    background: {
      canvas: "#FAF8F5",    // Trắng ngà ấm (Warm Ivory)
      surface: "#FFFFFF",   // Trắng tinh khiết (Card / Modal)
      subtle: "#F3EFEA",    // Kem Alabaster (Section xen kẽ / vùng phụ)
      muted: "#EAE4DC",     // Nền chip / hover nhẹ
    },
    text: {
      primary: "#141C2B",   // Đậm (Warm Charcoal Navy)
      secondary: "#4A5568", // Vừa (Slate Stone)
      muted: "#7B8494",     // Nhạt (Muted Warm Gray)
      onPrimary: "#FFFFFF",
    },
    border: {
      default: "#E6E1DA",
      light: "#EFECE6",
      focus: "#0F223D",
    },
    status: {
      success: { main: "#1F6F54", light: "#EBF5F0", dark: "#16523D" },
      warning: { main: "#B4690E", light: "#FDF4E7", dark: "#8C4F08" },
      error: { main: "#A83232", light: "#FCEEED", dark: "#7F2323" },
      info: { main: "#1E3A5F", light: "#EDF2F8", dark: "#0F223D" },
    },
  },
  fonts: {
    serif: "'Playfair Display', Georgia, 'Times New Roman', serif",
    sans: "'Be Vietnam Pro', 'Inter', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif",
  },
  radii: {
    sm: 8,   // Chip, Badge
    md: 12,  // Button, Input, Select
    lg: 16,  // Card, Image container
    xl: 24,  // Hero banner, Modal
  },
  shadows: {
    xs: "0 1px 2px 0 rgba(20, 28, 43, 0.04)",
    card: "0 4px 20px -2px rgba(20, 28, 43, 0.05), 0 1px 3px -1px rgba(20, 28, 43, 0.03)",
    elevated: "0 12px 32px -4px rgba(20, 28, 43, 0.08), 0 4px 12px -2px rgba(20, 28, 43, 0.04)",
    floating: "0 20px 48px -8px rgba(20, 28, 43, 0.12)",
  },
  layout: {
    containerMaxWidth: "1280px",
  },
} as const;

const CustomTheme = createTheme({
  spacing: 8, // Thang 8px chuẩn (0.5 = 4px, 1 = 8px, 2 = 16px, 3 = 24px, 4 = 32px...)
  palette: {
    mode: "light",
    primary: {
      main: MEGO_TOKENS.colors.primary.main,
      light: MEGO_TOKENS.colors.primary.light,
      dark: MEGO_TOKENS.colors.primary.dark,
      contrastText: MEGO_TOKENS.colors.primary.contrastText,
    },
    secondary: {
      main: MEGO_TOKENS.colors.accent.main,
      light: MEGO_TOKENS.colors.accent.light,
      dark: MEGO_TOKENS.colors.accent.dark,
      contrastText: MEGO_TOKENS.colors.accent.contrastText,
    },
    background: {
      default: MEGO_TOKENS.colors.background.canvas,
      paper: MEGO_TOKENS.colors.background.surface,
    },
    text: {
      primary: MEGO_TOKENS.colors.text.primary,
      secondary: MEGO_TOKENS.colors.text.secondary,
      disabled: MEGO_TOKENS.colors.text.muted,
    },
    divider: MEGO_TOKENS.colors.border.default,
    success: MEGO_TOKENS.colors.status.success,
    warning: MEGO_TOKENS.colors.status.warning,
    error: MEGO_TOKENS.colors.status.error,
    info: MEGO_TOKENS.colors.status.info,
  },
  typography: {
    fontFamily: MEGO_TOKENS.fonts.sans,
    h1: {
      fontFamily: MEGO_TOKENS.fonts.serif,
      fontSize: "2.75rem", // 44px
      fontWeight: 600,
      lineHeight: 1.18,
      letterSpacing: "-0.02em",
      color: MEGO_TOKENS.colors.text.primary,
    },
    h2: {
      fontFamily: MEGO_TOKENS.fonts.serif,
      fontSize: "2rem", // 32px
      fontWeight: 600,
      lineHeight: 1.24,
      letterSpacing: "-0.015em",
      color: MEGO_TOKENS.colors.text.primary,
    },
    h3: {
      fontFamily: MEGO_TOKENS.fonts.serif,
      fontSize: "1.5rem", // 24px
      fontWeight: 600,
      lineHeight: 1.3,
      letterSpacing: "-0.01em",
      color: MEGO_TOKENS.colors.text.primary,
    },
    h4: {
      fontFamily: MEGO_TOKENS.fonts.sans,
      fontSize: "1.25rem", // 20px
      fontWeight: 600,
      lineHeight: 1.35,
      color: MEGO_TOKENS.colors.text.primary,
    },
    h5: {
      fontFamily: MEGO_TOKENS.fonts.sans,
      fontSize: "1.0625rem", // 17px
      fontWeight: 600,
      lineHeight: 1.4,
      color: MEGO_TOKENS.colors.text.primary,
    },
    h6: {
      fontFamily: MEGO_TOKENS.fonts.sans,
      fontSize: "0.9375rem", // 15px
      fontWeight: 600,
      lineHeight: 1.45,
      color: MEGO_TOKENS.colors.text.primary,
    },
    subtitle1: {
      fontSize: "1rem", // 16px
      fontWeight: 500,
      lineHeight: 1.55,
      color: MEGO_TOKENS.colors.text.secondary,
    },
    subtitle2: {
      fontSize: "0.875rem", // 14px
      fontWeight: 600,
      lineHeight: 1.5,
      color: MEGO_TOKENS.colors.text.secondary,
    },
    body1: {
      fontSize: "1rem", // 16px
      fontWeight: 400,
      lineHeight: 1.6,
      color: MEGO_TOKENS.colors.text.primary,
    },
    body2: {
      fontSize: "0.875rem", // 14px
      fontWeight: 400,
      lineHeight: 1.55,
      color: MEGO_TOKENS.colors.text.secondary,
    },
    caption: {
      fontSize: "0.75rem", // 12px
      fontWeight: 500,
      lineHeight: 1.45,
      color: MEGO_TOKENS.colors.text.muted,
    },
    overline: {
      fontSize: "0.75rem", // 12px
      fontWeight: 600,
      letterSpacing: "0.08em",
      lineHeight: 1.4,
      textTransform: "uppercase",
      color: MEGO_TOKENS.colors.accent.dark,
    },
    button: {
      fontFamily: MEGO_TOKENS.fonts.sans,
      fontSize: "0.875rem",
      fontWeight: 600,
      textTransform: "none",
      letterSpacing: "0.01em",
    },
  },
  shape: {
    borderRadius: MEGO_TOKENS.radii.md,
  },
  components: {
    MuiPaper: {
      styleOverrides: {
        root: {
          backgroundImage: "none",
          borderColor: MEGO_TOKENS.colors.border.default,
        },
        rounded: {
          borderRadius: `${MEGO_TOKENS.radii.lg}px`,
        },
        elevation1: {
          boxShadow: MEGO_TOKENS.shadows.card,
        },
      },
    },
    MuiCard: {
      styleOverrides: {
        root: {
          backgroundImage: "none",
          borderRadius: `${MEGO_TOKENS.radii.lg}px`,
          border: `1px solid ${MEGO_TOKENS.colors.border.default}`,
          boxShadow: MEGO_TOKENS.shadows.card,
          transition: "transform 200ms cubic-bezier(0.4, 0, 0.2, 1), box-shadow 200ms cubic-bezier(0.4, 0, 0.2, 1)",
        },
      },
    },
    MuiButton: {
      defaultProps: {
        disableElevation: true,
      },
      styleOverrides: {
        root: {
          borderRadius: `${MEGO_TOKENS.radii.md}px`,
          textTransform: "none",
          fontWeight: 600,
          padding: "10px 20px",
          boxShadow: "none",
          transition: "all 180ms cubic-bezier(0.4, 0, 0.2, 1)",
          "&:hover": {
            boxShadow: "none",
          },
          "&.MuiButton-containedPrimary": {
            backgroundColor: MEGO_TOKENS.colors.primary.main,
            color: "#FFFFFF",
            "&:hover": {
              backgroundColor: MEGO_TOKENS.colors.primary.light,
            },
          },
          "&.MuiButton-containedSecondary": {
            backgroundColor: MEGO_TOKENS.colors.accent.main,
            color: "#FFFFFF",
            "&:hover": {
              backgroundColor: MEGO_TOKENS.colors.accent.dark,
            },
          },
        },
        outlined: {
          borderColor: MEGO_TOKENS.colors.border.default,
          color: MEGO_TOKENS.colors.text.primary,
          "&:hover": {
            borderColor: MEGO_TOKENS.colors.primary.main,
            backgroundColor: MEGO_TOKENS.colors.background.subtle,
          },
        },
      },
    },
    MuiOutlinedInput: {
      styleOverrides: {
        root: {
          borderRadius: `${MEGO_TOKENS.radii.md}px`,
          backgroundColor: MEGO_TOKENS.colors.background.surface,
          transition: "border-color 180ms ease, box-shadow 180ms ease",
          "& .MuiOutlinedInput-notchedOutline": {
            borderColor: MEGO_TOKENS.colors.border.default,
          },
          "&:hover .MuiOutlinedInput-notchedOutline": {
            borderColor: MEGO_TOKENS.colors.text.secondary,
          },
          "&.Mui-focused .MuiOutlinedInput-notchedOutline": {
            borderColor: MEGO_TOKENS.colors.primary.main,
            borderWidth: "1.5px",
          },
        },
      },
    },
    MuiTextField: {
      defaultProps: {
        variant: "outlined",
        size: "medium",
      },
    },
    MuiChip: {
      styleOverrides: {
        root: {
          borderRadius: `${MEGO_TOKENS.radii.sm}px`,
          fontWeight: 500,
          fontSize: "0.75rem",
        },
      },
    },
    MuiDialog: {
      styleOverrides: {
        paper: {
          borderRadius: `${MEGO_TOKENS.radii.xl}px`,
          boxShadow: MEGO_TOKENS.shadows.floating,
          border: `1px solid ${MEGO_TOKENS.colors.border.default}`,
        },
      },
    },
    MuiTab: {
      styleOverrides: {
        root: {
          textTransform: "none",
          fontWeight: 600,
          fontSize: "0.875rem",
          minHeight: 44,
        },
      },
    },
  },
});

export default CustomTheme;
