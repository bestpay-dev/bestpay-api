package com.bestpay.auth.service;

import com.bestpay.auth.domain.SocialAccount;
import com.bestpay.auth.domain.SocialProvider;
import com.bestpay.auth.repository.SocialAccountRepository;
import com.bestpay.user.domain.User;
import com.bestpay.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SocialUserService {

    private final SocialAccountRepository socialAccountRepository;
    private final UserRepository userRepository;

    public record Result(User user, boolean newUser) {
    }

    /** 소셜 계정에 연결된 회원을 찾고, 없으면 새 고객으로 가입시킨다. */
    @Transactional
    public Result findOrCreate(SocialProvider provider, String providerUserId, String nickname) {
        return socialAccountRepository.findByProviderAndProviderUserId(provider, providerUserId)
                .map(account -> new Result(account.getUser(), false))
                .orElseGet(() -> {
                    User user = userRepository.save(User.newCustomer(nickname));
                    socialAccountRepository.save(new SocialAccount(user, provider, providerUserId));
                    return new Result(user, true);
                });
    }
}
