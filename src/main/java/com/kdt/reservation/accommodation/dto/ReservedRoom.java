package com.kdt.reservation.accommodation.dto;

import java.util.List;

public record ReservedRoom(
        Long roomId,
        String name,
        List<ReservedRange> reservedRanges
) {
}
