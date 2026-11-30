package com.kdt.reservation.reservation;

import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.review.ReviewRepository;
import com.kdt.reservation.room.RoomRepository;
import com.kdt.reservation.user.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

// ReservationService 테스트 (예약 단건 조회)
@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ReviewRepository reviewRepository;

    @InjectMocks
    private ReservationService reservationService;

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
