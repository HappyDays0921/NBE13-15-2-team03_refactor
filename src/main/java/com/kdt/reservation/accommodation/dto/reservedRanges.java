package com.kdt.reservation.accommodation.dto;

import com.kdt.reservation.reservation.Reservation;

import java.time.LocalDate;

public record reservedRanges(
        LocalDate checkInDate,
        LocalDate checkOutDate
) {
    public static reservedRanges from(Reservation r){
        return new reservedRanges(r.getCheck_in_date(),r.getCheck_out_date());
    }

}
