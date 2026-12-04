package com.kdt.reservation.payment;

import java.time.LocalDate;

public record PaymentCompletedEvent(Long reservationId, LocalDate checkoutDate) {
}
