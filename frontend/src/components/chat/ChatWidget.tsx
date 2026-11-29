import { useEffect } from "react";
import { Box, Fab, Grow, ThemeProvider, Tooltip, useMediaQuery, useTheme } from "@mui/material";
import CloseIcon from "@mui/icons-material/Close";
import { useLocation } from "react-router-dom";
import { useTranslation } from "react-i18next";
import CustomTheme from "../../themes/CustomTheme";
import { setChatOpen } from "../../stores/chatSlice";
import { useAppDispatch, useAppSelector } from "../../stores/store";
import { getChatRole } from "../../data/chatSuggestions";
import { useChat } from "../../hooks/useChat";
import { getChatEndpointForRole } from "../../services/chatService";
import type { ChatUserRole } from "../../types/chat";
import ChatPanel, { PENDING_CHAT_BOOK_KEY } from "./ChatPanel";

const CHAT_HIDDEN_ROUTES = [
  "/login",
  "/partner/login",
  "/partner/register",
  "/partner/register/status",
  "/admin/login",
  "/register",
  "/forgot-password",
  "/reset-password",
  "/verify-email",
] as const;

export interface ChatWidgetProps {
  role?: ChatUserRole;
  endpoint?: string;
}

function ChatWidgetContent({ role: fixedRole, endpoint: fixedEndpoint }: ChatWidgetProps) {
  const dispatch = useAppDispatch();
  const location = useLocation();
  const { t } = useTranslation();
  const theme = useTheme();
  const reducedMotion = useMediaQuery("(prefers-reduced-motion: reduce)");
  const { isOpen, messages, isLoading, error } = useAppSelector((state) => state.chat);
  const auth = useAppSelector((state) => state.auth);
  const currentPath = location.pathname.replace(/\/+$/, "") || "/";
  const isDedicatedPartnerOrAdminRoute =
    currentPath.startsWith("/partner") || currentPath.startsWith("/admin");

  // Nếu đây là widget mặc định ở App.tsx (không truyền fixedRole), ẩn trên các route /partner và /admin
  // vì PartnerLayout và AdminLayout đã gắn riêng ChatWidget với endpoint /chat/partner và /chat/admin.
  const hiddenByAuthRoute = CHAT_HIDDEN_ROUTES.some((route) => currentPath === route);
  const hidden = hiddenByAuthRoute || (!fixedRole && isDedicatedPartnerOrAdminRoute);

  const resolvedRole: ChatUserRole =
    fixedRole ??
    (getChatRole(auth.user?.role, auth.isAuthenticated) === "CUSTOMER" ? "CUSTOMER" : "GUEST");
  const resolvedEndpoint = fixedEndpoint ?? getChatEndpointForRole(resolvedRole);
  const { sendMessage, addBookingSuccessMessage, retry, clearConversation } = useChat(
    resolvedRole,
    resolvedEndpoint,
  );

  useEffect(() => {
    if (hidden) dispatch(setChatOpen(false));
  }, [dispatch, hidden]);

  // Nếu vừa đăng nhập xong và có phòng đang chờ đặt trên Chat -> tự động mở lại khung Chatbox
  useEffect(() => {
    if (auth.isAuthenticated && !hidden) {
      try {
        if (sessionStorage.getItem(PENDING_CHAT_BOOK_KEY)) {
          dispatch(setChatOpen(true));
        }
      } catch {
        // Ignore storage error
      }
    }
  }, [auth.isAuthenticated, dispatch, hidden]);

  useEffect(() => {
    if (!isOpen || hidden) return;
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") dispatch(setChatOpen(false));
    };
    document.addEventListener("keydown", handleKeyDown);
    return () => document.removeEventListener("keydown", handleKeyDown);
  }, [dispatch, hidden, isOpen]);

  if (hidden) return null;

  const toggle = () => dispatch(setChatOpen(!isOpen));

  return (
    <>
      <Box
        sx={{
          position: "fixed",
          right: "max(16px, env(safe-area-inset-right, 0px))",
          bottom: "calc(16px + env(safe-area-inset-bottom, 0px))",
          zIndex: theme.zIndex.modal - 1,
        }}
      >
        <Tooltip title={isOpen ? t("chat.close") : t("chat.open")}>
          <Fab
            color="primary"
            size="large"
            onClick={toggle}
            aria-label={isOpen ? t("chat.close") : t("chat.open")}
            aria-expanded={isOpen}
            aria-controls={isOpen ? "mego-chat-panel" : undefined}
            sx={{
              position: "relative",
              p: 0,
              width: 60,
              height: 60,
              bgcolor: "#1677FF",
              color: "#FFFFFF",
              boxShadow: "0 8px 24px rgba(22, 119, 255, 0.35)",
              border: "2.5px solid #FFFFFF",
              transition: "transform 0.2s ease-in-out, box-shadow 0.2s ease-in-out, background-color 0.2s ease-in-out",
              "&:hover": {
                bgcolor: "#0F62D4",
                transform: "scale(1.06)",
                boxShadow: "0 12px 28px rgba(22, 119, 255, 0.45)",
              },
              "&:focus-visible": { outline: "3px solid #1677FF", outlineOffset: 3 },
            }}
          >
            {isOpen ? (
              <CloseIcon sx={{ fontSize: 26 }} />
            ) : (
              <>
                <Box
                  component="img"
                  src="/assets/mego-ai.png"
                  alt="MEGO AI"
                  sx={{
                    width: "100%",
                    height: "100%",
                    objectFit: "cover",
                    borderRadius: "50%",
                  }}
                  onError={(e: any) => {
                    e.currentTarget.src = "/mego-ai.png";
                  }}
                />
                <Box
                  sx={{
                    position: "absolute",
                    bottom: 2,
                    right: 2,
                    width: 13,
                    height: 13,
                    borderRadius: "50%",
                    bgcolor: "#10B981",
                    border: "2px solid #FFFFFF",
                    boxShadow: "0 0 0 2px rgba(16, 185, 129, 0.3)",
                  }}
                />
              </>
            )}
          </Fab>
        </Tooltip>
      </Box>

      <Grow in={isOpen} timeout={reducedMotion ? 0 : 180} mountOnEnter unmountOnExit>
        <Box
          id="mego-chat-panel"
          sx={{
            position: "fixed",
            right: "max(16px, env(safe-area-inset-right, 0px))",
            bottom: "calc(88px + env(safe-area-inset-bottom, 0px))",
            zIndex: theme.zIndex.modal - 1,
            width: 400,
            height: 600,
            maxWidth: "calc(100vw - 32px)",
            maxHeight: "calc(100dvh - 104px - env(safe-area-inset-top, 0px) - env(safe-area-inset-bottom, 0px))",
            "@media (max-width: 639px)": {
              right: "max(12px, env(safe-area-inset-right, 0px))",
              bottom: "calc(84px + env(safe-area-inset-bottom, 0px))",
              width: "calc(100vw - 24px)",
              height: "calc(100dvh - 100px - env(safe-area-inset-top, 0px) - env(safe-area-inset-bottom, 0px))",
              maxHeight: "none",
            },
          }}
        >
          <ChatPanel
            role={resolvedRole}
            messages={messages}
            isLoading={isLoading}
            error={error}
            onClose={() => dispatch(setChatOpen(false))}
            onClear={clearConversation}
            onSend={sendMessage}
            onRetry={retry}
            onBookingComplete={addBookingSuccessMessage}
          />
        </Box>
      </Grow>
    </>
  );
}

export default function ChatWidget(props: ChatWidgetProps = {}) {
  return (
    <ThemeProvider theme={CustomTheme}>
      <ChatWidgetContent {...props} />
    </ThemeProvider>
  );
}
