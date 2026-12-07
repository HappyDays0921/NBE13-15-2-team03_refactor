package com.kdt.reservation.accommodation.dto;

import com.kdt.reservation.reservation.Reservation;

import java.time.LocalDate;

public record ReservedRange(
        LocalDate checkInDate,
        LocalDate checkOutDate
) {
    public static ReservedRange from(Reservation r){
        return new ReservedRange(r.getCheck_in_date(),r.getCheck_out_date());
    }

}
