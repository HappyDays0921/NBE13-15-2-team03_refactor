package com.kdt.reservation.reservation;

import java.time.LocalDateTime;

public record ReservationCancelledResponse(
        Long reservationId,
        Status status,
        LocalDateTime cancelledAt,
        RefundSummary refund
) {
    public record RefundSummary(
            Integer amount,
            Integer refundedPoint
    ){}
    public static ReservationCancelledResponse from(Reservation reservation,
                                                    LocalDateTime cancelTime,
                                                    Integer amount,
                                                    Integer refundPoint ){
        if(amount != null)
            return  new ReservationCancelledResponse(
                    reservation.getId(),
                    reservation.getStatus(),
                    cancelTime,
                    new RefundSummary(amount,
                            refundPoint));
        return new ReservationCancelledResponse(
                reservation.getId(),
                reservation.getStatus(),
                cancelTime,
                null);
    }

}
