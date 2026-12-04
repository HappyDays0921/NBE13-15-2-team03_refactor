package com.kdt.reservation.reservation;

import com.kdt.reservation.accommodation.Accommodation;
import com.kdt.reservation.common.delayedjob.DelayedJobScheduler;
import com.kdt.reservation.common.delayedjob.JobType;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.hostblock.HostBlockService;
import com.kdt.reservation.review.ReviewRepository;
import com.kdt.reservation.room.Room;
import com.kdt.reservation.room.RoomRepository;
import com.kdt.reservation.user.UserRepository;
import com.kdt.reservation.user.Users;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

// ReservationService 테스트 (예약 단건 조회, 예약 생성 시 만료 작업 예약)
@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-04T03:00:00Z");

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private HostBlockService hostBlockService;

    @Mock
    private DelayedJobScheduler delayedJobScheduler;

    @Mock
    private Clock clock;

    @InjectMocks
    private ReservationService reservationService;

    @Test
    @DisplayName("예약을 생성하면 결제 기한 시각에 만료 작업을 예약한다")
    void create_schedulesExpireJob() {
        Users host = mock(Users.class);
        given(host.getId()).willReturn(2L);
        Accommodation accommodation = new Accommodation();
        accommodation.setUser(host);
        Room room = new Room();
        room.setAccommodation(accommodation);
        room.setStandard_capacity(2);
        room.setMax_capacity(4);
        room.setPrice(100_000);
        Reservation saved = new Reservation();
        saved.setId(501L);
        given(roomRepository.findById(10L)).willReturn(Optional.of(room));
        given(userRepository.findById(1L)).willReturn(Optional.of(mock(Users.class)));
        given(reservationRepository.save(any(Reservation.class))).willReturn(saved);
        given(clock.instant()).willReturn(NOW);
        CreateReservationRequest request = new CreateReservationRequest(
                10L, LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 26), 2);

        reservationService.create(request, 1L);

        then(delayedJobScheduler).should()
                .schedule(JobType.RESERVATION_EXPIRE, 501L, NOW.plus(Reservation.PAYMENT_TIMEOUT));
    }

    @Test
    @DisplayName("예약이 있으면 예약 엔티티를 돌려준다")
    void getOrThrow_found() {
        Reservation reservation = new Reservation();
        given(reservationRepository.findById(501L)).willReturn(Optional.of(reservation));

        assertThat(reservationService.getOrThrow(501L)).isSameAs(reservation);
    }

    @Test
    @DisplayName("예약이 없으면 RESERVATION_NOT_FOUND를 던진다")
    void getOrThrow_notFound() {
        given(reservationRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> reservationService.getOrThrow(999L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.RESERVATION_NOT_FOUND);
    }
}
