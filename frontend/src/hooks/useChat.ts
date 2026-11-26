import { useCallback, useEffect, useRef } from "react";
import axios from "axios";
import { useTranslation } from "react-i18next";
import { useAppDispatch, useAppSelector } from "../stores/store";
import {
  addMessage,
  clearChat,
  setChatError,
  setChatLoading,
  setMessages,
} from "../stores/chatSlice";
import {
  CHAT_MOCK_FAILURE_CODE,
  chatService,
  getChatEndpointForRole,
} from "../services/chatService";
import type {
  ChatBookingResponse,
  ChatHistoryMessage,
  ChatMessage,
  ChatRoomCard,
  ChatUserRole,
} from "../types/chat";

interface FailedAttempt {
  message: string;
  history: ChatHistoryMessage[];
}

const getRoleStorageKey = (role: ChatUserRole): string => {
  const normalized = role === "GUEST" ? "CUSTOMER" : role;
  return `mego_chat_messages_${normalized}`;
};

const getRoleConvIdKey = (role: ChatUserRole): string => {
  const normalized = role === "GUEST" ? "CUSTOMER" : role;
  return `mego_chat_conv_id_${normalized}`;
};

const loadRoleMessages = (role: ChatUserRole): ChatMessage[] => {
  try {
    const raw = sessionStorage.getItem(getRoleStorageKey(role));
    if (!raw) return [];
    const parsed: unknown = JSON.parse(raw);
    return Array.isArray(parsed) ? (parsed as ChatMessage[]) : [];
  } catch {
    return [];
  }
};

const saveRoleMessages = (role: ChatUserRole, msgs: ChatMessage[]): void => {
  try {
    const key = getRoleStorageKey(role);
    if (msgs.length === 0) {
      sessionStorage.removeItem(key);
    } else {
      sessionStorage.setItem(key, JSON.stringify(msgs));
    }
  } catch {
    // Ignore storage error
  }
};

const createMessage = (
  role: ChatMessage["role"],
  content: string,
  extra?: {
    cards?: ChatRoomCard[];
    bookingConfirmation?: ChatBookingResponse;
  },
): ChatMessage => ({
  id: globalThis.crypto?.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(36).slice(2)}`,
  role,
  content,
  createdAt: new Date().toISOString(),
  ...(extra?.cards && extra.cards.length > 0 ? { cards: extra.cards } : {}),
  ...(extra?.bookingConfirmation ? { bookingConfirmation: extra.bookingConfirmation } : {}),
});

export const useChat = (role: ChatUserRole, endpoint?: string) => {
  const dispatch = useAppDispatch();
  const messages = useAppSelector((state) => state.chat.messages);
  const isLoading = useAppSelector((state) => state.chat.isLoading);
  const isAuthenticated = useAppSelector((state) => state.auth.isAuthenticated);
  const { t, i18n } = useTranslation();
  const controllerRef = useRef<AbortController | null>(null);
  const requestVersionRef = useRef(0);
  const failedAttemptRef = useRef<FailedAttempt | null>(null);
  const resolvedEndpoint = endpoint ?? getChatEndpointForRole(role);
  const isCustomerOrGuest = role === "CUSTOMER" || role === "GUEST";

  const cancelPendingRequest = useCallback(() => {
    requestVersionRef.current += 1;
    controllerRef.current?.abort();
    controllerRef.current = null;
    dispatch(setChatLoading(false));
  }, [dispatch]);

  // Khi chuyển đổi giữa các role (CUSTOMER / PARTNER / ADMIN), nạp đúng lịch sử của role đó để không lẫn hội thoại
  useEffect(() => {
    failedAttemptRef.current = null;
    cancelPendingRequest();
    dispatch(setChatError(null));
    dispatch(setMessages(loadRoleMessages(role)));
    return cancelPendingRequest;
  }, [cancelPendingRequest, dispatch, isAuthenticated, role]);

  useEffect(() => {
    saveRoleMessages(role, messages);
  }, [messages, role]);

  const formatFriendlyHttpError = useCallback(
    (error: unknown, language: "vi" | "en"): string => {
      if (error instanceof Error && error.message === CHAT_MOCK_FAILURE_CODE) {
        return t("chat.mockError");
      }
      if (axios.isAxiosError<{ message?: unknown }>(error)) {
        const status = error.response?.status;
        const serverMessage =
          typeof error.response?.data?.message === "string"
            ? error.response.data.message.trim()
            : "";

        if (status === 401) {
          return language === "en"
            ? "Your session has expired or you are not signed in (401). Please sign in to continue chatting."
            : "Phiên đăng nhập đã hết hạn hoặc bạn chưa đăng nhập (401). Vui lòng đăng nhập lại để sử dụng Trợ lý AI.";
        }
        if (status === 403) {
          return language === "en"
            ? "Your account does not have permission to access this role's AI assistant (403)."
            : serverMessage ||
                "Tài khoản hiện tại không có quyền sử dụng trợ lý của vai trò này (403). Vui lòng đăng nhập đúng tài khoản.";
        }
        if (serverMessage) {
          return serverMessage;
        }
      }
      return t("chat.requestError");
    },
    [t],
  );

  const runRequest = useCallback(
    async (message: string, history: ChatHistoryMessage[], addUserMessage: boolean) => {
      const requestVersion = ++requestVersionRef.current;
      const controller = new AbortController();
      controllerRef.current?.abort();
      controllerRef.current = controller;
      failedAttemptRef.current = { message, history };
      if (addUserMessage) dispatch(addMessage(createMessage("user", message)));
      dispatch(setChatError(null));
      dispatch(setChatLoading(true));

      const language = i18n.resolvedLanguage?.toLowerCase().startsWith("en") ? "en" : "vi";

      try {
        let savedConvId: string | undefined;
        try {
          savedConvId = sessionStorage.getItem(getRoleConvIdKey(role)) || undefined;
        } catch {
          // Ignore
        }

        const response = await chatService.sendMessage(
          {
            message,
            conversationId: savedConvId,
            history,
            role,
            language,
          },
          { signal: controller.signal, endpoint: resolvedEndpoint },
        );
        if (requestVersion !== requestVersionRef.current) return;

        if (response.conversationId) {
          try {
            sessionStorage.setItem(getRoleConvIdKey(role), response.conversationId);
          } catch {
            // Ignore
          }
        }

        // Khung chat của Partner và Admin chỉ hiển thị văn bản, không hiện thẻ phòng
        dispatch(
          addMessage(
            createMessage("assistant", response.reply, {
              cards: isCustomerOrGuest ? response.cards : undefined,
            }),
          ),
        );
        failedAttemptRef.current = null;
      } catch (error: unknown) {
        if (requestVersion !== requestVersionRef.current || controller.signal.aborted) return;
        dispatch(setChatError(formatFriendlyHttpError(error, language)));
      } finally {
        if (requestVersion === requestVersionRef.current) {
          controllerRef.current = null;
          dispatch(setChatLoading(false));
        }
      }
    },
    [dispatch, formatFriendlyHttpError, i18n.resolvedLanguage, isCustomerOrGuest, resolvedEndpoint, role],
  );

  const sendMessage = useCallback(
    (content: string) => {
      const message = content.trim();
      if (!message || isLoading) return;
      const history = messages.map(({ role: messageRole, content: messageContent }) => ({
        role: messageRole,
        content: messageContent,
      }));
      void runRequest(message, history, true);
    },
    [isLoading, messages, runRequest],
  );

  const addBookingSuccessMessage = useCallback(
    (result: ChatBookingResponse) => {
      if (!isCustomerOrGuest) return;
      dispatch(
        addMessage(
          createMessage(
            "assistant",
            `MeGo đã ghi nhận yêu cầu đặt phòng ${result.roomName} tại ${result.hotelName}. Mã xác nhận của quý khách là ${result.bookingCode}.`,
            { bookingConfirmation: result },
          ),
        ),
      );
    },
    [dispatch, isCustomerOrGuest],
  );

  const retry = useCallback(() => {
    const failedAttempt = failedAttemptRef.current;
    if (!failedAttempt || isLoading) return;
    void runRequest(failedAttempt.message, failedAttempt.history, false);
  }, [isLoading, runRequest]);

  const clearConversation = useCallback(() => {
    cancelPendingRequest();
    failedAttemptRef.current = null;
    try {
      sessionStorage.removeItem(getRoleStorageKey(role));
      sessionStorage.removeItem(getRoleConvIdKey(role));
    } catch {
      // Ignore
    }
    dispatch(clearChat());
  }, [cancelPendingRequest, dispatch, role]);

  return { sendMessage, addBookingSuccessMessage, retry, clearConversation };
};
