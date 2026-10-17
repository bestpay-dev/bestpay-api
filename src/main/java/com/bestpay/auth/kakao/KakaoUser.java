package com.bestpay.auth.kakao;

/**
 * 카카오에서 받아온 회원 정보 중 BestPay가 쓰는 값만.
 */
public record KakaoUser(String id, String nickname) {
}
