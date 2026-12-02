package com.inimu.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 日付境界をJSTに固定し、テストでは時計を差し替えられるようにする。 */
@Configuration
public class TimeConfig {
    @Bean
    Clock clock() {
        return Clock.system(ZoneId.of("Asia/Tokyo"));
    }
}
