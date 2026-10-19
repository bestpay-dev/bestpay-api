package com.bestpay.auth.controller;

import com.bestpay.auth.dto.KakaoLoginRequest;
import com.bestpay.auth.dto.LoginResponse;
import com.bestpay.auth.dto.RefreshTokenRequest;
import com.bestpay.auth.service.AuthService;
import com.bestpay.auth.service.TokenPair;
import com.bestpay.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@SecurityRequirements   // 로그인 없이 호출 가능 (Swagger에 자물쇠 표시 안 함)
@Tag(name = "인증", description = "카카오 로그인과 토큰 재발급")
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "카카오 로그인", description = "카카오 인가 코드로 로그인합니다. 첫 로그인이면 자동 가입(newUser=true)되고, phoneVerified=false면 휴대폰 인증이 필요합니다.")
    @PostMapping("/kakao")
    public ApiResponse<LoginResponse> loginWithKakao(@Valid @RequestBody KakaoLoginRequest request) {
        return ApiResponse.ok(authService.loginWithKakao(request.code(), request.redirectUri()));
    }

    @Operation(summary = "토큰 재발급", description = "리프레시 토큰으로 새 토큰 쌍을 받습니다. 기존 리프레시 토큰은 폐기되며, 폐기된 토큰을 다시 쓰면 해당 회원의 모든 토큰이 폐기됩니다.")
    @PostMapping("/refresh")
    public ApiResponse<TokenPair> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ApiResponse.ok(authService.refresh(request.refreshToken()));
    }

    @Operation(summary = "로그아웃", description = "리프레시 토큰을 폐기합니다.")
    @PostMapping("/logout")
    public ApiResponse<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request.refreshToken());
        return ApiResponse.ok();
    }
}
