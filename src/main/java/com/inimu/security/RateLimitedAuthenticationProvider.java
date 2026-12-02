package com.inimu.security;

import java.nio.charset.StandardCharsets;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.stereotype.Component;

/** 失敗回数の確認から結果の記録までを直列化し、同時試行のすり抜けを防ぐ。 */
@Component
public class RateLimitedAuthenticationProvider implements AuthenticationProvider {
    private final DaoAuthenticationProvider delegate;
    private final LoginAttemptLimiter limiter;

    public RateLimitedAuthenticationProvider(AdminUserDetailsService users,
            org.springframework.security.crypto.password.PasswordEncoder encoder, LoginAttemptLimiter limiter) {
        this.delegate = new DaoAuthenticationProvider(users);
        this.delegate.setPasswordEncoder(encoder);
        this.limiter = limiter;
    }

    @Override
    public synchronized Authentication authenticate(Authentication authentication) throws AuthenticationException {
        String username = authentication.getName();
        // 極端に長いIDをそのまま制限用メモリに保持しない。
        String key = username.length() <= 64 ? username : username.substring(0, 64);
        String address = authentication.getDetails() instanceof WebAuthenticationDetails details ? details.getRemoteAddress() : "unknown";
        limiter.check(key, address);
        Object raw = authentication.getCredentials();
        String password = raw == null ? "" : raw.toString();
        try {
            if (username.isBlank() || username.length() > 64 || password.isEmpty()
                    || password.getBytes(StandardCharsets.UTF_8).length > 72) throw new BadCredentialsException("認証に失敗しました。");
            Authentication result = delegate.authenticate(authentication);
            limiter.success(key, address);
            return result;
        } catch (InternalAuthenticationServiceException ex) {
            // DB障害などは認証失敗としてカウントしない。
            throw ex;
        } catch (AuthenticationException ex) {
            limiter.failure(key, address);
            throw ex;
        }
    }

    @Override
    public boolean supports(Class<?> type) { return UsernamePasswordAuthenticationToken.class.isAssignableFrom(type); }
}
