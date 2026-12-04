package com.kdt.reservation.common.delayedjob;

import com.kdt.reservation.payment.PaymentCompletedEvent;
import com.kdt.reservation.point.PointEarnPolicy;
import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationCreatedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Clock;
import java.time.Instant;

@Component
@RequiredArgsConstructor
public class DelayedJobEventListener {
    private final DelayedJobScheduler delayedJobScheduler;
    private final PointEarnPolicy pointEarnPolicy;
    private final Clock clock;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPaymentCompleted(PaymentCompletedEvent event) {
        this.delayedJobScheduler.schedule(JobType.POINT_EARN, event.reservationId(), pointEarnPolicy.earnAt(event.checkoutDate()));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReservationCreated(ReservationCreatedEvent event) {
        this.delayedJobScheduler.schedule(JobType.RESERVATION_EXPIRE, event.reservationId(), Instant.now(this.clock).plus(Reservation.PAYMENT_TIMEOUT));
    }
}
