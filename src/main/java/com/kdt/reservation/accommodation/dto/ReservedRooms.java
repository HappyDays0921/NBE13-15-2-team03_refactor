package com.kdt.reservation.accommodation.dto;

import java.time.LocalDate;
import java.util.List;

public record ReservedRooms(
        Long accommodationId,
        LocalDate from,
        LocalDate to,
        List<RoomList>rooms
) {
    public static ReservedRooms from(Long id, LocalDate from, LocalDate to, List<RoomList>rooms){
        return new ReservedRooms(id,
                from,
                to,
                rooms);
    }
}
