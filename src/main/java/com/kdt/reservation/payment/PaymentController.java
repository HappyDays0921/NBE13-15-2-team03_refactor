package com.kdt.reservation.payment;

import com.kdt.reservation.common.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class PaymentController {
    private final PaymentService paymentService;

    //10.1 결제하여 예약을 확정 POST /api/reservations/{id}/payments
    @PostMapping("/api/reservations/{id}/payments")
    public ApiResponse<PaymentResponse> paymentExecution(
            @PathVariable("id") Long reservationId,
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody PaymentRequest request){
        return this.paymentService.executePay(reservationId,userId,request);
    }

}
