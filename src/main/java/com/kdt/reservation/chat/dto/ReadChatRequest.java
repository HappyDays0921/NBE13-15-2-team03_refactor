package com.kdt.reservation.chat.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ReadChatRequest(
        @NotNull @Positive Long lastReadMessageId
) {
}