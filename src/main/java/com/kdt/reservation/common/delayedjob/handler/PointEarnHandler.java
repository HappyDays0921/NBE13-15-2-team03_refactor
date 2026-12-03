package com.kdt.reservation.common.delayedjob.handler;

import com.kdt.reservation.common.delayedjob.DelayedJobHandler;
import com.kdt.reservation.common.delayedjob.JobType;
import com.kdt.reservation.point.PointHistoryRepository;
import com.kdt.reservation.point.PointService;
import com.kdt.reservation.point.PointType;
import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationRepository;
import com.kdt.reservation.reservation.Status;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

@Slf4j
@Component
@RequiredArgsConstructor
public class PointEarnHandler implements DelayedJobHandler {
    private final PointHistoryRepository pointHistoryRepository;
    private final PointService pointService;
    private final ReservationRepository reservationRepository;
    private final Clock clock;

    @Override
    public JobType type() {
        return JobType.POINT_EARN;
    }

    @Override
    @Transactional
    public void handle(Long targetId) {
        //포인트 적립 시접은 체크아웃 다음날 11시
        //targetId는 reservatoinId

        Reservation reservation = reservationRepository.findWithLockById(targetId).orElse(null);
        if(reservation == null){
            log.error("can not find reservation");
            return;
        }

        Long userId = reservation.getUser().getId();
        LocalDate checkOutDate = reservation.getCheck_out_date();
        Status status = reservation.getStatus();
        LocalDate now = LocalDate.now(this.clock);

        boolean alreadyEarn = this.pointHistoryRepository
                .existsByReservationIdAndPointType(reservation.getId(), PointType.EARN);
        if(alreadyEarn){
            log.error("point history already exists");
            return;
        }


        //다시한번 Status가 confirmed인지 확인
        if(status != Status.CONFIRMED){
            log.warn("reservation Status mismatch");
            return;
        }

        //체크하는 당일이 checkOutDate +1 인지 확인
        if(!checkOutDate.plusDays(1).equals(now)){
            log.warn("checkOutDate mismatch");
            return;
        }


        pointService.earn(reservation);


    }
}
