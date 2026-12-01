package com.kdt.reservation.accommodation.dto;

import java.util.List;

public record RoomList(
        Long roomId,
        String name,
        List<reservedRanges> reservedRanges
) {
}
