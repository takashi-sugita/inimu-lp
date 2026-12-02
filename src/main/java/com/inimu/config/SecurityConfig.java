package com.inimu.config;

import com.inimu.security.RateLimitedAuthenticationException;
import com.inimu.security.RateLimitedAuthenticationProvider;
import com.inimu.security.SecurityErrorWriter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

/** 管理APIと画面を保護し、更新系にはCSRFを要求する。 */
@Configuration
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, RateLimitedAuthenticationProvider provider,
                                            SecurityErrorWriter errors) throws Exception {
        http.authenticationManager(new ProviderManager(provider))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/", "/index.html", "/reserve.html", "/confirm.html", "/complete.html",
                        "/css/**", "/js/**", "/assets/**", "/admin/login", "/api/csrf", "/api/workshops", "/api/reservations/draft", "/api/reservations/completed").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/admin/login", "/api/reservations/confirm", "/api/reservations").permitAll()
                .requestMatchers(HttpMethod.DELETE, "/api/reservations/draft").permitAll()
                .requestMatchers(request -> {
                    String path = request.getRequestURI().substring(request.getContextPath().length());
                    return path.startsWith("/admin/") && path.endsWith(".html");
                }).denyAll()
                .requestMatchers("/api/admin/**", "/admin/**").hasRole("ADMIN")
                .anyRequest().denyAll())
            .csrf(csrf -> csrf.csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint((request, response, exception) -> {
                    if (request.getRequestURI().substring(request.getContextPath().length()).startsWith("/api/"))
                        errors.write(response, 401, "UNAUTHENTICATED", "ログインしてください。");
                    else response.sendRedirect(request.getContextPath() + "/admin/login");
                })
                .accessDeniedHandler((request, response, exception) ->
                    errors.write(response, 403, "FORBIDDEN", "権限またはセキュリティ情報を確認してください。")))
            .formLogin(form -> form.loginPage("/admin/login").loginProcessingUrl("/api/admin/login")
                .successHandler((request, response, authentication) -> response.setStatus(204))
                .failureHandler((request, response, exception) -> {
                    if (exception instanceof RateLimitedAuthenticationException)
                        errors.write(response, 429, "TOO_MANY_REQUESTS", "時間をおいて再試行してください。");
                    else if (exception instanceof InternalAuthenticationServiceException)
                        errors.write(response, 500, "INTERNAL_ERROR", "処理できませんでした。時間をおいて再試行してください。");
                    else errors.write(response, 401, "UNAUTHENTICATED", "ログインIDまたはパスワードを確認してください。");
                }))
            // LogoutFilterは認可フィルターより前に動くため、認証済み管理者のみ処理する。
            .logout(logout -> logout.logoutRequestMatcher(request -> {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                return "POST".equals(request.getMethod()) && "/api/admin/logout".equals(request.getRequestURI().substring(request.getContextPath().length()))
                        && auth != null && auth.isAuthenticated()
                        && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
            }).invalidateHttpSession(true).deleteCookies("JSESSIONID")
              .logoutSuccessHandler((request, response, authentication) -> response.setStatus(204)))
            .sessionManagement(session -> session.sessionFixation(fixation -> fixation.changeSessionId()));
        return http.build();
    }
}
