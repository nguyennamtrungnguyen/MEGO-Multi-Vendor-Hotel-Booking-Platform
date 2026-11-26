import { useEffect, useRef } from "react";
import { Box } from "@mui/material";
import type { ChatMessage, ChatRoomCard } from "../../types/chat";
import ChatMessageItem from "./ChatMessageItem";
import TypingIndicator from "./TypingIndicator";

interface ChatMessageListProps {
  messages: ChatMessage[];
  isLoading: boolean;
  showCards?: boolean;
  onStartQuickBook: (card: ChatRoomCard) => void;
}

export default function ChatMessageList({
  messages,
  isLoading,
  showCards = true,
  onStartQuickBook,
}: ChatMessageListProps) {
  const listRef = useRef<HTMLOListElement>(null);

  useEffect(() => {
    const list = listRef.current;
    if (list) list.scrollTop = list.scrollHeight;
  }, [messages.length, isLoading]);

  return (
    <Box
      ref={listRef}
      component="ol"
      aria-live="polite"
      aria-relevant="additions text"
      sx={{
        listStyle: "none",
        m: 0,
        p: 1.5,
        display: "flex",
        flexDirection: "column",
        gap: 1.5,
        flex: 1,
        overflowY: "auto",
        bgcolor: "var(--bg-page, #FAF8F5)",
      }}
    >
      {messages.map((message) => (
        <ChatMessageItem
          key={message.id}
          message={message}
          showCards={showCards}
          onStartQuickBook={onStartQuickBook}
        />
      ))}
      {isLoading && (
        <Box component="li">
          <TypingIndicator />
        </Box>
      )}
    </Box>
  );
}
