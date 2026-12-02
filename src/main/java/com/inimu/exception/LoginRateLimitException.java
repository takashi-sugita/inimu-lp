package com.inimu.exception;

/** ログイン試行が制限されている場合。 */
public class LoginRateLimitException extends RuntimeException {
    public LoginRateLimitException() { super("時間をおいて再試行してください。"); }
}
