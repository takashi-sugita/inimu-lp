package com.inimu.exception;

import com.inimu.dto.ReservationInput;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.http.MediaType;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 本番API実装前にJSONの型と共通エラー応答を検証する。 */
@WebMvcTest(controllers = ValidationHttpTest.TestController.class,
        excludeAutoConfiguration = {SecurityAutoConfiguration.class, UserDetailsServiceAutoConfiguration.class})
@AutoConfigureMockMvc(addFilters = false)
@Import(ValidationHttpTest.TestController.class)
class ValidationHttpTest {
    @Autowired MockMvc mvc;

    @RestController
    static class TestController {
        @PostMapping("/test/input")
        void input(@RequestBody ReservationInput input) { }

        @GetMapping("/test/error/{kind}")
        void error(@PathVariable String kind) {
            switch (kind) {
                case "validation" -> throw new BusinessValidationException(Map.of("people", "人数を確認してください。"));
                case "not-found" -> throw new ResourceNotFoundException("対象がありません。");
                case "conflict" -> throw new ConflictException("再確認してください。");
                case "limited" -> throw new LoginRateLimitException();
                default -> throw new IllegalStateException("sensitive internal detail");
            }
        }
    }

    @Test
    void rejectsFractionAndMalformedJson() throws Exception {
        mvc.perform(post("/test/input").contentType(MediaType.APPLICATION_JSON).content("{\"people\":1.5}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mvc.perform(post("/test/input").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors").isMap());
    }

    @Test
    void errorsUseJsonNoStoreAndHideInternalDetails() throws Exception {
        mvc.perform(get("/test/error/validation")).andExpect(status().isBadRequest())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.fieldErrors.people").value("人数を確認してください。"));
        mvc.perform(get("/test/error/not-found")).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/test/error/conflict")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONFLICT"));
        mvc.perform(get("/test/error/limited")).andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
        mvc.perform(get("/test/error/unexpected")).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("処理できませんでした。時間をおいて再試行してください。"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }
}
