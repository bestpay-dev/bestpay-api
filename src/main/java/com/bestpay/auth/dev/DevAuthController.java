package com.bestpay.auth.dev;

import com.bestpay.auth.service.TokenPair;
import com.bestpay.global.response.ApiResponse;
import com.bestpay.user.domain.UserRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Profile("local")
@RestController
@RequestMapping("/api/v1/dev")
@RequiredArgsConstructor
@SecurityRequirements   // 로그인 없이 호출 가능 (Swagger에 자물쇠 표시 안 함)
@Tag(name = "개발용 (local 전용)", description = "local 프로필에서만 존재합니다. 운영에는 배포되지 않습니다.")
public class DevAuthController {

    private final DevAuthService devAuthService;

    @PostMapping("/login")
    @Operation(summary = "개발용 로그인",
            description = "카카오 없이 토큰을 발급합니다. 응답의 accessToken을 Authorize 버튼에 붙여넣으세요. "
                    + "role: CUSTOMER(고객) 또는 ADMIN(사장님, /api/v1/admin/** 접근 가능)")
    public ApiResponse<TokenPair> login(@Valid @RequestBody DevLoginRequest request) {
        return ApiResponse.ok(devAuthService.login(request.role()));
    }

    public record DevLoginRequest(@NotNull UserRole role) {
    }
}
