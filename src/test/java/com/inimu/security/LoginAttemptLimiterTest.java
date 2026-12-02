package com.inimu.security;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.Executors;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class LoginAttemptLimiterTest {
    private static class MutableClock extends Clock {
        Instant now = Instant.parse("2026-12-01T00:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Test
    void fiveFailuresLimitOnlyMatchingPairUntilFifteenMinutes() {
        MutableClock clock = new MutableClock();
        LoginAttemptLimiter limiter = new LoginAttemptLimiter(clock);
        for (int i = 0; i < 5; i++) {
            limiter.check("user", "127.0.0.1");
            limiter.failure("user", "127.0.0.1");
        }
        assertThatThrownBy(() -> limiter.check("user", "127.0.0.1")).isInstanceOf(RateLimitedAuthenticationException.class);
        limiter.check("user", "127.0.0.2");
        limiter.check("another", "127.0.0.1");
        clock.now = clock.now.plusSeconds(899);
        assertThatThrownBy(() -> limiter.check("user", "127.0.0.1")).isInstanceOf(RateLimitedAuthenticationException.class);
        clock.now = clock.now.plusSeconds(1);
        limiter.check("user", "127.0.0.1");
        limiter.failure("user", "127.0.0.1");
        limiter.success("user", "127.0.0.1");
        for (int i = 0; i < 5; i++) { limiter.check("user", "127.0.0.1"); limiter.failure("user", "127.0.0.1"); }
        assertThatThrownBy(() -> limiter.check("user", "127.0.0.1")).isInstanceOf(RateLimitedAuthenticationException.class);
    }

    @Test
    void concurrentFailuresCannotBypassTheLimit() throws Exception {
        AdminUserDetailsService users = mock(AdminUserDetailsService.class);
        when(users.loadUserByUsername("missing")).thenThrow(new UsernameNotFoundException("not found"));
        RateLimitedAuthenticationProvider provider = new RateLimitedAuthenticationProvider(users, new BCryptPasswordEncoder(), new LoginAttemptLimiter(new MutableClock()));
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger failed = new AtomicInteger();
        AtomicInteger limited = new AtomicInteger();
        try (var pool = Executors.newFixedThreadPool(6)) {
            var jobs = java.util.stream.IntStream.range(0, 6).mapToObj(i -> pool.submit(() -> {
                start.await();
                try { provider.authenticate(UsernamePasswordAuthenticationToken.unauthenticated("missing", "bad")); }
                catch (RateLimitedAuthenticationException ex) { limited.incrementAndGet(); }
                catch (BadCredentialsException ex) { failed.incrementAndGet(); }
                return null;
            })).toList();
            start.countDown();
            for (var job : jobs) job.get();
        }
        assertThat(failed.get()).isEqualTo(5);
        assertThat(limited.get()).isEqualTo(1);
    }
}
