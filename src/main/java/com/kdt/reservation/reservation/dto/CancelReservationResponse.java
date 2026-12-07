package com.kdt.reservation.reservation.dto;

import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationStatus;

import java.time.LocalDateTime;

public record CancelReservationResponse(
        Long reservationId,
        ReservationStatus status,
        LocalDateTime cancelledAt,
        RefundSummary refund
) {
    public record RefundSummary(
            Integer amount,
            Integer refundedPoint
    ){}
    public static CancelReservationResponse from(Reservation reservation,
                                                    LocalDateTime cancelTime,
                                                    Integer amount,
                                                    Integer refundPoint ){
        if(amount != null)
            return  new CancelReservationResponse(
                    reservation.getId(),
                    reservation.getStatus(),
                    cancelTime,
                    new RefundSummary(amount,
                            refundPoint));
        return new CancelReservationResponse(
                reservation.getId(),
                reservation.getStatus(),
                cancelTime,
                null);
    }

}
