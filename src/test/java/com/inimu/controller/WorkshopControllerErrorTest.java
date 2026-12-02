package com.inimu.controller;

import com.inimu.exception.GlobalExceptionHandler;
import com.inimu.service.WorkshopService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** DB障害時にSQLや接続情報を公開しないことを確認する。 */
@WebMvcTest(controllers = WorkshopController.class,
        excludeAutoConfiguration = {SecurityAutoConfiguration.class, UserDetailsServiceAutoConfiguration.class})
@AutoConfigureMockMvc(addFilters = false)
@Import({WorkshopController.class, GlobalExceptionHandler.class})
class WorkshopControllerErrorTest {
    @Autowired MockMvc mvc;
    @MockitoBean WorkshopService workshops;

    @Test
    void databaseFailureReturnsGenericJson() throws Exception {
        when(workshops.findActive()).thenThrow(new DataAccessResourceFailureException("database internal detail"));
        mvc.perform(get("/api/workshops")).andExpect(status().isInternalServerError())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("処理できませんでした。時間をおいて再試行してください。"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }
}
