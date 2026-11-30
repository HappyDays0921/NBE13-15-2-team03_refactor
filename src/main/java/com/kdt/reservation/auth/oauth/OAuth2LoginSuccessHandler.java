package com.kdt.reservation.auth.oauth;

import com.kdt.reservation.auth.AuthService;
import com.kdt.reservation.auth.RefreshTokenCookieProvider;
import com.kdt.reservation.auth.dto.SocialLoginResult;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorResponse;
import com.kdt.reservation.common.response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * 소셜 로그인 3단계: 성공하면 우리 JWT 를 발급한다 (api-spec 4.2, 가정 5번)
 *
 * 리다이렉트 없이 JSON 본문으로 응답한다 (프론트가 생기면 프론트 주소로 리다이렉트하도록 바꿀 수 있음)
 * - 본문: { "status": 200, "data": { accessToken, ..., isNewUser, profileCompleted } }
 * - 쿠키: refresh 토큰 (일반 로그인과 같음)
 */
@Component
@RequiredArgsConstructor
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final AuthService authService;
    private final RefreshTokenCookieProvider cookieProvider;
    private final ObjectMapper objectMapper;

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        // loadUser() 가 돌려준 상자를 꺼낸다
        SocialLoginUser loginUser = (SocialLoginUser) authentication.getPrincipal();

        response.setContentType("application/json;charset=UTF-8");

        try {
            SocialLoginResult result = authService.socialLogin(loginUser.getUserId(), loginUser.isNewUser());

            response.addHeader(HttpHeaders.SET_COOKIE, cookieProvider.create(result.refreshToken()).toString());
            response.setStatus(HttpServletResponse.SC_OK);
            // 공통 응답 형식 { status, data } 를 그대로 쓴다
            objectMapper.writeValue(response.getWriter(), new ApiResponse.Body<>(200, result.response()));
        } catch (BusinessException e) {
            // 필터 단계라 GlobalExceptionHandler 가 못 잡아서 직접 에러 응답을 쓴다
            response.setStatus(e.getErrorCode().getStatus().value());
            objectMapper.writeValue(response.getWriter(), ErrorResponse.of(e.getErrorCode()));
        }
    }
}