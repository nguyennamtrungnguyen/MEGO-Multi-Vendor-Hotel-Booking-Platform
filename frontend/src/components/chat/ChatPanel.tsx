import { useEffect, useState } from "react";
import { Alert, Box, Button, IconButton, Paper, Tooltip, Typography, useTheme } from "@mui/material";
import CloseIcon from "@mui/icons-material/Close";
import DeleteOutlineIcon from "@mui/icons-material/DeleteOutlined";
import { useLocation, useNavigate } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { toast } from "react-toastify";
import { useAppSelector } from "../../stores/store";
import type {
  ChatBookingResponse,
  ChatMessage,
  ChatRoomCard,
  ChatUserRole,
} from "../../types/chat";
import ChatBookingWizard from "./ChatBookingWizard";
import ChatInput from "./ChatInput";
import ChatMessageList from "./ChatMessageList";
import SuggestedPrompts from "./SuggestedPrompts";

export const PENDING_CHAT_BOOK_KEY = "mego_pending_chat_book";

interface ChatPanelProps {
  role: ChatUserRole;
  messages: ChatMessage[];
  isLoading: boolean;
  error: string | null;
  onClose: () => void;
  onClear: () => void;
  onSend: (message: string) => void;
  onRetry: () => void;
  onBookingComplete: (result: ChatBookingResponse) => void;
}

export default function ChatPanel({
  role,
  messages,
  isLoading,
  error,
  onClose,
  onClear,
  onSend,
  onRetry,
  onBookingComplete,
}: ChatPanelProps) {
  const { t } = useTranslation();
  const theme = useTheme();
  const navigate = useNavigate();
  const location = useLocation();
  const isAuthenticated = useAppSelector((state) => state.auth.isAuthenticated);
  const [activeWizardCard, setActiveWizardCard] = useState<ChatRoomCard | null>(null);
  const isCustomerOrGuest = role === "CUSTOMER" || role === "GUEST";
  const roleSubtitle =
    role === "PARTNER"
      ? "Trợ lý Quản lý Khách sạn • Dành cho Đối tác"
      : role === "ADMIN"
        ? "Trợ lý Điều hành Hệ thống • Dành cho Admin"
        : "Trợ lý thông minh • Sẵn sàng hỗ trợ";

  // Tự động khôi phục phòng đang chọn để đặt sau khi người dùng đăng nhập xong và quay lại (chỉ dành cho Customer)
  useEffect(() => {
    if (!isAuthenticated || !isCustomerOrGuest) return;
    try {
      const saved = sessionStorage.getItem(PENDING_CHAT_BOOK_KEY);
      if (saved) {
        sessionStorage.removeItem(PENDING_CHAT_BOOK_KEY);
        const parsed = JSON.parse(saved) as ChatRoomCard;
        if (parsed && parsed.hotelId && parsed.roomId) {
          queueMicrotask(() => setActiveWizardCard(parsed));
        }
      }
    } catch {
      // Ignore storage error
    }
  }, [isAuthenticated, isCustomerOrGuest]);

  const handleStartQuickBook = (card: ChatRoomCard) => {
    if (!isCustomerOrGuest) return;
    if (!isAuthenticated) {
      try {
        sessionStorage.setItem(PENDING_CHAT_BOOK_KEY, JSON.stringify(card));
      } catch {
        // Ignore storage error
      }
      toast.info("Vui lòng đăng nhập tài khoản để đặt phòng trực tiếp trên Chatbox.", {
        position: "top-right",
      });
      const redirectUrl = location.pathname + location.search;
      onClose();
      navigate(`/login?redirect=${encodeURIComponent(redirectUrl)}`);
      return;
    }
    setActiveWizardCard(card);
  };

  const handleClearAll = () => {
    setActiveWizardCard(null);
    try {
      sessionStorage.removeItem(PENDING_CHAT_BOOK_KEY);
    } catch {
      // Ignore
    }
    onClear();
  };

  return (
    <Paper
      component="section"
      role="dialog"
      aria-labelledby="mego-chat-title"
      elevation={5}
      sx={{
        display: "flex",
        flexDirection: "column",
        width: "100%",
        height: "100%",
        overflow: "hidden",
        border: "1px solid var(--card-border, #E2E8F0)",
        borderRadius: "16px",
        bgcolor: "var(--bg-page, #FAF8F5)",
        color: "var(--text-primary, #141C2B)",
        boxShadow: "var(--shadow-floating, 0 20px 48px -8px rgba(20, 28, 43, 0.16))",
      }}
    >
      <Box
        component="header"
        sx={{
          display: "flex",
          alignItems: "center",
          gap: 1.25,
          px: 1.75,
          py: 1.25,
          background: "linear-gradient(135deg, #1677FF 0%, #2563EB 100%)",
          color: "#FFFFFF",
          borderBottom: "1px solid rgba(255, 255, 255, 0.14)",
        }}
      >
        <Box
          component="img"
          src="/assets/mego-ai.png"
          alt="MEGO AI"
          sx={{
            width: 34,
            height: 34,
            borderRadius: "50%",
            border: "2px solid rgba(255, 255, 255, 0.9)",
            boxShadow: "0 2px 8px rgba(0, 0, 0, 0.2)",
            objectFit: "cover",
            bgcolor: "#fff",
            flexShrink: 0,
          }}
          onError={(e: any) => {
            e.currentTarget.src = "/mego-ai.png";
          }}
        />
        <Box sx={{ flex: 1, minWidth: 0 }}>
          <Box sx={{ display: "flex", alignItems: "center", gap: 0.75 }}>
            <Typography id="mego-chat-title" variant="subtitle1" sx={{ color: "inherit", fontWeight: 700, fontSize: "0.95rem", lineHeight: 1.2 }}>
              {t("chat.assistantName")}
            </Typography>
            <Box
              component="span"
              sx={{
                fontSize: "0.62rem",
                fontWeight: 700,
                px: 0.7,
                py: 0.15,
                borderRadius: "6px",
                bgcolor: "rgba(255, 255, 255, 0.2)",
                border: "1px solid rgba(255, 255, 255, 0.35)",
                color: "#FFFFFF",
                letterSpacing: "0.03em",
              }}
            >
              AI 2.0
            </Box>
          </Box>
          <Typography variant="caption" sx={{ color: "rgba(255, 255, 255, 0.9)", fontSize: "0.72rem", display: "flex", alignItems: "center", gap: 0.5 }}>
            <Box component="span" sx={{ width: 6, height: 6, borderRadius: "50%", bgcolor: "#4ADE80", display: "inline-block" }} />
            {roleSubtitle}
          </Typography>
        </Box>
        <Tooltip title={t("chat.clear")}>
          <span>
            <IconButton
              onClick={handleClearAll}
              disabled={messages.length === 0 && !error}
              aria-label={t("chat.clear")}
              color="inherit"
              size="small"
              sx={{ "&:focus-visible": { outline: "2px solid currentColor" } }}
            >
              <DeleteOutlineIcon fontSize="small" />
            </IconButton>
          </span>
        </Tooltip>
        <Tooltip title={t("chat.close")}>
          <IconButton
            onClick={onClose}
            aria-label={t("chat.close")}
            color="inherit"
            size="small"
            sx={{ "&:focus-visible": { outline: "2px solid currentColor" } }}
          >
            <CloseIcon fontSize="small" />
          </IconButton>
        </Tooltip>
      </Box>

      {messages.length === 0 ? (
        <Box
          sx={{
            display: "flex",
            flex: 1,
            flexDirection: "column",
            justifyContent: "center",
            overflowY: "auto",
            bgcolor: "var(--bg-page, #FAF8F5)",
          }}
        >
          <Box sx={{ px: 2.5, pt: 3, pb: 2, textAlign: "center" }}>
            <Box
              sx={{
                position: "relative",
                display: "inline-block",
                mb: 1.5,
              }}
            >
              <Box
                component="img"
                src="/assets/mego-ai.png"
                alt="MEGO AI Avatar"
                sx={{
                  width: 72,
                  height: 72,
                  borderRadius: "50%",
                  border: "3px solid var(--card-bg, #FFFFFF)",
                  boxShadow: "0 8px 24px rgba(22, 119, 255, 0.22)",
                  objectFit: "cover",
                  bgcolor: "var(--card-bg, #FFFFFF)",
                  animation: "mego-float 3s ease-in-out infinite",
                  "@keyframes mego-float": {
                    "0%, 100%": { transform: "translateY(0px)" },
                    "50%": { transform: "translateY(-6px)" },
                  },
                }}
                onError={(e: any) => {
                  e.currentTarget.src = "/mego-ai.png";
                }}
              />
              <Box
                sx={{
                  position: "absolute",
                  bottom: 3,
                  right: 3,
                  width: 16,
                  height: 16,
                  borderRadius: "50%",
                  bgcolor: "#10B981",
                  border: "2.5px solid var(--card-bg, #FFFFFF)",
                }}
              />
            </Box>
            <Typography
              variant="h6"
              sx={{
                fontWeight: 800,
                fontSize: "1.05rem",
                color: "var(--text-primary, #141C2B)",
                mb: 0.5,
              }}
            >
              {t("chat.greeting")}
            </Typography>
            <Typography
              variant="body2"
              sx={{
                fontSize: "0.82rem",
                lineHeight: 1.5,
                maxWidth: 320,
                mx: "auto",
                color: "var(--text-secondary, #4A5568)",
              }}
            >
              {t("chat.intro")}
            </Typography>
          </Box>
          <SuggestedPrompts role={role} onSelect={onSend} />
        </Box>
      ) : (
        <ChatMessageList
          messages={messages}
          isLoading={isLoading}
          showCards={isCustomerOrGuest}
          onStartQuickBook={handleStartQuickBook}
        />
      )}

      {/* Khung Đặt phòng từng bước (3 bước) ngay trong Chatbox — chỉ mở cho CUSTOMER đã đăng nhập */}
      {isCustomerOrGuest && isAuthenticated && activeWizardCard && (
        <ChatBookingWizard
          card={activeWizardCard}
          onCancel={() => setActiveWizardCard(null)}
          onSuccess={(result) => {
            setActiveWizardCard(null);
            onBookingComplete(result);
          }}
        />
      )}

      {error && (
        <Alert
          severity="error"
          role="alert"
          action={
            <Button color="inherit" size="small" onClick={onRetry} disabled={isLoading}>
              {t("chat.retry")}
            </Button>
          }
          sx={{ mx: 1.25, mb: 1, alignItems: "center", "& .MuiAlert-message": { overflowWrap: "anywhere" } }}
        >
          {error}
        </Alert>
      )}

      <ChatInput disabled={isLoading} onSend={onSend} />
    </Paper>
  );
}
