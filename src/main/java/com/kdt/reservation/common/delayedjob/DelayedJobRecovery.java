package com.kdt.reservation.common.delayedjob;

import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
public class DelayedJobRecovery {
    private final ReservationRepository reservationRepository;
    private final DelayedJobScheduler delayedJobScheduler;
    private final Clock clock;

    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 30 11 * * *", zone = "Asia/Seoul")
    public void recover() {
        LocalDateTime threshold = LocalDateTime.now().minus(Reservation.PAYMENT_TIMEOUT);
        List<Long> expiredIds = this.reservationRepository.findExpiredPendingIds(threshold);
        expiredIds.forEach((id) -> this.delayedJobScheduler.schedule(JobType.RESERVATION_EXPIRE, id, Instant.now(this.clock)));
    }
}
