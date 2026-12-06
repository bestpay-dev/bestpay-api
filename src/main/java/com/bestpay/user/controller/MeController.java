package com.bestpay.user.controller;

import com.bestpay.global.response.ApiResponse;
import com.bestpay.global.security.AuthUser;
import com.bestpay.user.dto.MeResponse;
import com.bestpay.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me")
@RequiredArgsConstructor
@Tag(name = "내 정보", description = "로그인한 회원 정보")
public class MeController {

    private final UserService userService;

    @Operation(summary = "내 정보 조회", description = "액세스 토큰이 필요합니다. 토큰이 없으면 UNAUTHORIZED, 만료되면 TOKEN_EXPIRED.")
    @GetMapping
    public ApiResponse<MeResponse> me(@AuthenticationPrincipal AuthUser authUser) {
        return ApiResponse.ok(userService.getMe(authUser.userId()));
    }
}
