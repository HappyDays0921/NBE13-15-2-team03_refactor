package com.kdt.reservation.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

// ReviewController 테스트 (리뷰 작성)
@WebMvcTest(ReviewController.class)
@AutoConfigureMockMvc(addFilters = false)
class ReviewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReviewService reviewService;

    private static final UsernamePasswordAuthenticationToken LOGIN_USER_1 =
            new UsernamePasswordAuthenticationToken(1L, null, List.of(new SimpleGrantedAuthority("ROLE_GUEST")));

    private static final String VALID_BODY = """
            {
              "reservationId": 501,
              "rating": 5,
              "title": "바다가 바로 보여요",
              "body": "방이 깨끗하고\\n직원분들이 친절했습니다.",
              "imageUrls": ["/images/2026/12/8f3a1c.jpg", "/images/2026/12/9b2d4e.jpg"]
            }
            """;

    @BeforeEach
    void setUpLogin() {
        SecurityContextHolder.getContext().setAuthentication(LOGIN_USER_1);
    }

    @AfterEach
    void clearLogin() {
        SecurityContextHolder.clearContext();
    }

    private ResultActions postReview(String body) throws Exception {
        return mockMvc.perform(post("/api/reviews")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private void expectInvalidInput(String body, String field) throws Exception {
        postReview(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value(field));

        verify(reviewService, never()).createReview(any(), any());
    }

    @Test
    @DisplayName("리뷰 작성 성공 시 201과 reviewId를 돌려준다")
    void createReview_success() throws Exception {
        given(reviewService.createReview(eq(1L), any(CreateReviewRequest.class)))
                .willReturn(new CreateReviewResponse(77L));

        postReview(VALID_BODY)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.data.reviewId").value(77));

        ArgumentCaptor<CreateReviewRequest> captor = ArgumentCaptor.forClass(CreateReviewRequest.class);
        verify(reviewService).createReview(eq(1L), captor.capture());
        CreateReviewRequest request = captor.getValue();
        assertThat(request.reservationId()).isEqualTo(501L);
        assertThat(request.rating()).isEqualTo(5);
        assertThat(request.title()).isEqualTo("바다가 바로 보여요");
        assertThat(request.body()).isEqualTo("방이 깨끗하고\n직원분들이 친절했습니다.");
        assertThat(request.imageUrls())
                .containsExactly("/images/2026/12/8f3a1c.jpg", "/images/2026/12/9b2d4e.jpg");
    }

    @Test
    @DisplayName("title, body, imageUrls를 보내지 않아도 201을 돌려준다")
    void createReview_optionalFieldsOmitted() throws Exception {
        given(reviewService.createReview(eq(1L), any(CreateReviewRequest.class)))
                .willReturn(new CreateReviewResponse(78L));

        postReview("""
                { "reservationId": 501, "rating": 3 }
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.reviewId").value(78));

        ArgumentCaptor<CreateReviewRequest> captor = ArgumentCaptor.forClass(CreateReviewRequest.class);
        verify(reviewService).createReview(eq(1L), captor.capture());
        assertThat(captor.getValue().title()).isNull();
        assertThat(captor.getValue().body()).isNull();
        assertThat(captor.getValue().imageUrls()).isNull();
    }

    @Test
    @DisplayName("imageUrls가 빈 배열이어도 201을 돌려준다")
    void createReview_emptyImageUrls() throws Exception {
        given(reviewService.createReview(eq(1L), any(CreateReviewRequest.class)))
                .willReturn(new CreateReviewResponse(79L));

        postReview("""
                { "reservationId": 501, "rating": 3, "imageUrls": [] }
                """)
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("reservationId가 없으면 400 INVALID_INPUT을 돌려준다")
    void createReview_missingReservationId() throws Exception {
        expectInvalidInput("""
                { "rating": 5 }
                """, "reservationId");
    }

    @Test
    @DisplayName("rating이 없으면 400 INVALID_INPUT을 돌려준다")
    void createReview_missingRating() throws Exception {
        expectInvalidInput("""
                { "reservationId": 501 }
                """, "rating");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "6", "-1", "null"})
    @DisplayName("rating이 1~5 밖이거나 null이면 400 INVALID_INPUT을 돌려준다")
    void createReview_ratingOutOfRange(String rating) throws Exception {
        expectInvalidInput("""
                { "reservationId": 501, "rating": %s }
                """.formatted(rating), "rating");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"abc\"", "true"})
    @DisplayName("rating이 정수로 바꿀 수 없는 값이면 400 INVALID_INPUT을 돌려준다")
    void createReview_ratingNotInteger(String rating) throws Exception {
        expectInvalidInput("""
                { "reservationId": 501, "rating": %s }
                """.formatted(rating), "rating");
    }

    @Test
    @DisplayName("rating이 int 범위를 넘으면 400 INVALID_INPUT을 돌려준다")
    void createReview_ratingOverflow() throws Exception {
        postReview("""
                { "reservationId": 501, "rating": 99999999999 }
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"));

        verify(reviewService, never()).createReview(any(), any());
    }

    @ParameterizedTest
    @CsvSource(value = {"title|''", "title|'   '", "title|'\\n\\t'", "body|''", "body|'   '", "body|'\\n\\n'"},
            delimiter = '|')
    @DisplayName("title이나 body가 빈 문자열이거나 공백뿐이면 400 INVALID_INPUT을 돌려준다")
    void createReview_blankText(String field, String value) throws Exception {
        postReview("""
                { "reservationId": 501, "rating": 5, "%s": "%s" }
                """.formatted(field, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value(field))
                .andExpect(jsonPath("$.errors[0].reason").value("공백만 입력할 수 없습니다."));

        verify(reviewService, never()).createReview(any(), any());
    }

    @Test
    @DisplayName("title이 100자면 201을 돌려준다")
    void createReview_titleMaxLength() throws Exception {
        given(reviewService.createReview(eq(1L), any(CreateReviewRequest.class)))
                .willReturn(new CreateReviewResponse(80L));

        postReview("""
                { "reservationId": 501, "rating": 5, "title": "%s" }
                """.formatted("가".repeat(100)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("title이 100자를 넘으면 400 INVALID_INPUT을 돌려준다")
    void createReview_titleTooLong() throws Exception {
        expectInvalidInput("""
                { "reservationId": 501, "rating": 5, "title": "%s" }
                """.formatted("가".repeat(101)), "title");
    }

    @Test
    @DisplayName("body가 2000자를 넘으면 400 INVALID_INPUT을 돌려준다")
    void createReview_bodyTooLong() throws Exception {
        expectInvalidInput("""
                { "reservationId": 501, "rating": 5, "body": "%s" }
                """.formatted("가".repeat(2001)), "body");
    }

    @Test
    @DisplayName("imageUrls가 5개를 넘으면 400 INVALID_INPUT을 돌려준다")
    void createReview_tooManyImages() throws Exception {
        expectInvalidInput("""
                { "reservationId": 501, "rating": 5, "imageUrls": ["/1", "/2", "/3", "/4", "/5", "/6"] }
                """, "imageUrls");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"\"", "\"   \"", "null"})
    @DisplayName("imageUrls에 빈 값이 있으면 400 INVALID_INPUT을 돌려준다")
    void createReview_blankImageUrl(String url) throws Exception {
        expectInvalidInput("""
                { "reservationId": 501, "rating": 5, "imageUrls": ["/1", %s] }
                """.formatted(url), "imageUrls[1]");
    }

    @Test
    @DisplayName("요청 본문이 JSON이 아니면 400 INVALID_INPUT을 돌려준다")
    void createReview_malformedJson() throws Exception {
        postReview("{ \"reservationId\": ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"));

        verify(reviewService, never()).createReview(any(), any());
    }

    @ParameterizedTest
    @CsvSource({
            "REVIEW_NOT_ALLOWED, 400",
            "UNAUTHORIZED, 401",
            "RESERVATION_ACCESS_DENIED, 403",
            "RESERVATION_NOT_FOUND, 404",
            "REVIEW_ALREADY_EXISTS, 409"
    })
    @DisplayName("서비스가 던진 예외를 명세의 상태 코드와 에러 코드로 돌려준다")
    void createReview_businessErrors(ErrorCode errorCode, int expectedStatus) throws Exception {
        given(reviewService.createReview(eq(1L), any(CreateReviewRequest.class)))
                .willThrow(new BusinessException(errorCode));

        postReview(VALID_BODY)
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.error").value(errorCode.name()));
    }
}
