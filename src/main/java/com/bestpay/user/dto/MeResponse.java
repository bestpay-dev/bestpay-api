package com.bestpay.user.dto;

import com.bestpay.user.domain.User;
import com.bestpay.user.domain.UserRole;

public record MeResponse(Long id, String name, String phone, UserRole role, boolean phoneVerified, boolean marketingAgreed) {

    public static MeResponse from(User user) {
        return new MeResponse(
                user.getId(), user.getName(), user.getPhone(), user.getRole(),
                user.isPhoneVerified(), user.isMarketingAgreed());
    }
}
