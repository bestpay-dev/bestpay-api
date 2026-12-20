package com.bestpay.pickup.controller;

import com.bestpay.global.response.ApiResponse;
import com.bestpay.pickup.dto.PickupSlotsResponse;
import com.bestpay.pickup.service.PickupSlotService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/pickup-slots")
@RequiredArgsConstructor
@Tag(name = "픽업 시간", description = "선택할 수 있는 픽업 시간대")
public class PickupSlotController {

    private final PickupSlotService pickupSlotService;

    @Operation(summary = "픽업 시간 조회", description = "date를 생략하면 오늘. 오늘부터 7일까지. 로그인 불필요.")
    @SecurityRequirements
    @GetMapping
    public ApiResponse<PickupSlotsResponse> get(@RequestParam(required = false) LocalDate date) {
        return ApiResponse.ok(pickupSlotService.getSlots(date));
    }
}
