package com.inimu.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.util.HttpSessionMutexListener;

/** 同一セッションの複数リクエストが共有できるロックを作成する。 */
@Configuration
public class SessionConfig {
    @Bean
    HttpSessionMutexListener httpSessionMutexListener() { return new HttpSessionMutexListener(); }
}
