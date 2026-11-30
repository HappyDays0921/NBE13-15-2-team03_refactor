package com.kdt.reservation.reservation;

import com.kdt.reservation.reservation.dto.GuestSummary;
import com.kdt.reservation.reservation.dto.RoomSummary;

import java.time.LocalDate;
import java.time.LocalDateTime;

//숙소의 예약목록 응답 DTO
public record ReservedListResponse(
        Long reservationId,
        Status status,
        RoomSummary room,
        GuestSummary guest,
        LocalDate checkInDate,
        LocalDate checkOutDate,
        int guestCount,
        int totalPrice,
        LocalDateTime createdAt
) {
    public static ReservedListResponse from(Reservation reservation){
        return new ReservedListResponse(
                reservation.getId(),
                reservation.getStatus(),
                new RoomSummary(reservation.getRoom().getId(),
                        reservation.getRoom().getName()),
                new GuestSummary(reservation.getUser().getId(),
                        reservation.getUser().getName()),
                reservation.getCheck_in_date(),
                reservation.getCheck_out_date(),
                reservation.getGuest_count(),
                reservation.getTotal_price(),
                reservation.getCreated_at()
        );
    }
}
