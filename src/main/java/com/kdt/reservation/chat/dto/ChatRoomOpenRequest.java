package com.kdt.reservation.chat.dto;

import jakarta.validation.constraints.NotNull;

public record ChatRoomOpenRequest(
        @NotNull Long accommodationId
) {
}