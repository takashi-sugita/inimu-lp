package com.inimu.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/** 送信元とIDごとの失敗を保持し、期限切れと保持数を管理する。 */
@Component
public class LoginAttemptLimiter {
    private static final int MAX_ENTRIES = 10_000;
    private static final Duration WINDOW = Duration.ofMinutes(15);
    private final Clock clock;
    private final Map<Key, Attempt> attempts = new HashMap<>();

    public LoginAttemptLimiter(Clock clock) { this.clock = clock; }

    private record Key(String username, String address) { }
    private record Attempt(int failures, Instant expiresAt) { }

    /** 認証全体の直列化は呼び出し元が担う。 */
    public synchronized void check(String username, String address) {
        Instant now = clock.instant();
        attempts.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
        Attempt attempt = attempts.get(new Key(username, address));
        if ((attempt != null && attempt.failures() >= 5) || (attempt == null && attempts.size() >= MAX_ENTRIES))
            throw new RateLimitedAuthenticationException();
    }

    public synchronized void failure(String username, String address) {
        Key key = new Key(username, address);
        Attempt previous = attempts.get(key);
        int count = previous == null ? 1 : previous.failures() + 1;
        attempts.put(key, new Attempt(count, clock.instant().plus(WINDOW)));
    }

    public synchronized void success(String username, String address) { attempts.remove(new Key(username, address)); }
}
