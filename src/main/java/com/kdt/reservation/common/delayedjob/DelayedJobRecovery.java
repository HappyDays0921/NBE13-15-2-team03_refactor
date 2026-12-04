package com.kdt.reservation.common.delayedjob;

import com.kdt.reservation.point.PointEarnPolicy;
import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
public class DelayedJobRecovery {
    private final ReservationRepository reservationRepository;
    private final DelayedJobScheduler delayedJobScheduler;
    private final PointEarnPolicy pointEarnPolicy;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${kdt.delayed-job.expire-recovery-interval:PT1H}")
    public void recoverExpiredReservations() {
        LocalDateTime threshold = LocalDateTime.now().minus(Reservation.PAYMENT_TIMEOUT);
        List<Long> expiredIds = this.reservationRepository.findExpiredPendingIds(threshold);
        expiredIds.forEach((id) -> this.delayedJobScheduler.schedule(JobType.RESERVATION_EXPIRE, id, Instant.now(this.clock)));
    }

    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "${kdt.delayed-job.point-earn-recovery-cron:0 30 11 * * *}", zone = "Asia/Seoul")
    public void recoverPointEarn() {
        List<Reservation> pointEarnTargets = this.reservationRepository.findPointEarnTargets(LocalDate.now(this.clock));
        pointEarnTargets.forEach((reservation ->
                this.delayedJobScheduler.schedule(JobType.POINT_EARN, reservation.getId(), this.pointEarnPolicy.earnAt(reservation.getCheck_out_date()))
        ));
    }
}
