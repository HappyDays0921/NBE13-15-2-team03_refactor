package com.kdt.reservation.review;

import jakarta.validation.constraints.*;

import java.util.List;

public record CreateReviewRequest(
        @NotNull
        Long reservationId,

        @NotNull
        @Min(1)
        @Max(5)
        Integer rating,

        @Size(max = 100)
        @Pattern(regexp = NOT_BLANK_IF_PRESENT, message = MSG_BLANK_NOT_ALLOWED)
        String title,

        @Size(max = 2000)
        @Pattern(regexp = NOT_BLANK_IF_PRESENT, message = MSG_BLANK_NOT_ALLOWED)
        String body,

        @Size(max = 5)
        List<@NotBlank String> imageUrls
) {
    private static final String NOT_BLANK_IF_PRESENT = "(?s).*\\S.*";
    private static final String MSG_BLANK_NOT_ALLOWED = "공백만 입력할 수 없습니다.";
}
