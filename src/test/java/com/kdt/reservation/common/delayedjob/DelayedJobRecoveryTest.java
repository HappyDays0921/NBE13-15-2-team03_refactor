package com.kdt.reservation.common.delayedjob;

import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

// DelayedJobRecovery 테스트 (유실된 만료 작업 보정)
@ExtendWith(MockitoExtension.class)
class DelayedJobRecoveryTest {

    private static final Instant NOW = Instant.parse("2026-12-04T03:00:00Z");

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private DelayedJobScheduler delayedJobScheduler;

    @Mock
    private Clock clock;

    @InjectMocks
    private DelayedJobRecovery delayedJobRecovery;

    @Test
    @DisplayName("결제 기한이 지난 PENDING 예약마다 만료 작업을 지금 시각으로 예약한다")
    void recover_schedulesExpiredPending() {
        given(reservationRepository.findExpiredPendingIds(any())).willReturn(List.of(501L, 502L));
        given(clock.instant()).willReturn(NOW);

        delayedJobRecovery.recover();

        then(delayedJobScheduler).should().schedule(JobType.RESERVATION_EXPIRE, 501L, NOW);
        then(delayedJobScheduler).should().schedule(JobType.RESERVATION_EXPIRE, 502L, NOW);
        then(delayedJobScheduler).shouldHaveNoMoreInteractions();
    }

    @Test
    @DisplayName("결제 기한이 지난 PENDING 예약이 없으면 아무것도 예약하지 않는다")
    void recover_nothingToSchedule() {
        given(reservationRepository.findExpiredPendingIds(any())).willReturn(List.of());

        delayedJobRecovery.recover();

        then(delayedJobScheduler).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("만료 대상은 JVM 기본 시간대의 현재 시각에서 결제 기한을 뺀 시각 이전으로 조회한다")
    void recover_thresholdIsPaymentTimeoutAgo() {
        given(reservationRepository.findExpiredPendingIds(any())).willReturn(List.of());
        LocalDateTime before = LocalDateTime.now().minus(Reservation.PAYMENT_TIMEOUT);

        delayedJobRecovery.recover();

        LocalDateTime after = LocalDateTime.now().minus(Reservation.PAYMENT_TIMEOUT);
        ArgumentCaptor<LocalDateTime> threshold = ArgumentCaptor.forClass(LocalDateTime.class);
        then(reservationRepository).should().findExpiredPendingIds(threshold.capture());
        assertThat(threshold.getValue()).isBetween(before, after);
    }
}
