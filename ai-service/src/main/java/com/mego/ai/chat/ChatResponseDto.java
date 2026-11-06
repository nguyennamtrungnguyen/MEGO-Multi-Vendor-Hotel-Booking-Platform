package com.mego.ai.chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatResponseDto {

    private String reply;
    private String conversationId;
    private List<ChatRoomCardDto> cards;
    private Boolean triggerBookingWizard;
}

