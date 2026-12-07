package com.kdt.reservation.chat.dto;

// created: 이번에 새로 만들었으면 true (컨트롤러가 201 / 200 을 고르는 데 씀)
public record OpenChatRoomResponse(
        Long roomId,
        boolean created
) {
}