package com.inimu.security;

import org.springframework.security.core.AuthenticationException;

/** 認証フィルターから429を返すための例外。 */
public class RateLimitedAuthenticationException extends AuthenticationException {
    public RateLimitedAuthenticationException() { super("時間をおいて再試行してください。"); }
}
