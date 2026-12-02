package com.inimu.config;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/** DBへ接続できない場合は起動時に失敗させ、設定ミスを早期に発見する。 */
@Configuration
public class DatabaseConnectionCheck {
    @Bean
    ApplicationRunner checkDatabaseConnection(JdbcTemplate jdbcTemplate) {
        return args -> jdbcTemplate.queryForObject("SELECT 1", Integer.class);
    }
}
