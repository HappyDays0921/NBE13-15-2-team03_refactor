package com.kdt.reservation.point;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

@Component
public class PointEarnPolicy {
    private final LocalTime earnTime;
    private final Clock clock;

    @Autowired
    public PointEarnPolicy(@Value("${kdt.delayed-job.point-earn-time:11:00}") String earnTime, Clock clock) {
        this.earnTime = LocalTime.parse(earnTime);
        this.clock = clock;
    }

    public Instant earnAt(LocalDate checkoutDate) {
        return checkoutDate.plusDays(1)
                .atTime(this.earnTime)
                .atZone(this.clock.getZone())
                .toInstant();
    }

    public boolean isEarnable(LocalDate checkoutDate) {
        return !Instant.now(this.clock).isBefore(this.earnAt(checkoutDate));
    }
}
