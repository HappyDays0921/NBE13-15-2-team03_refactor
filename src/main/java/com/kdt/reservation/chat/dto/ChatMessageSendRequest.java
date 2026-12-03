package com.kdt.reservation.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// @NotBlank: null, "", "   "(공백만) 전부 거절
public record ChatMessageSendRequest(
        @NotBlank @Size(max = 500) String content
) {
}