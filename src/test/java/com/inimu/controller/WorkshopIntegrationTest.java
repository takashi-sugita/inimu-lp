package com.inimu.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 専用MySQLと実際のSecurityを通して公開APIを確認する。 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WorkshopIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @Test
    void returnsOnlyPublicFieldsForActiveWorkshop() throws Exception {
        mvc.perform(get("/api/workshops")).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].name").value("調香ワークショップ"))
                .andExpect(jsonPath("$[0].price").value(5500))
                .andExpect(jsonPath("$[0].durationMinutes").value(60))
                .andExpect(jsonPath("$[0].fragranceChoices").value(12))
                .andExpect(jsonPath("$[0].selectedFragrances").value(4))
                .andExpect(jsonPath("$[0].takeHome").value("香水10ml・選んだ香料4種類"))
                .andExpect(jsonPath("$[0].location").value("inimu STORE 浅草店"))
                .andExpect(jsonPath("$[0].active").doesNotExist())
                .andExpect(jsonPath("$[0].createdAt").doesNotExist())
                .andExpect(jsonPath("$[0].updatedAt").doesNotExist());
    }

    @Test
    void inactiveWorkshopIsNotReturned() throws Exception {
        jdbc.update("UPDATE workshops SET active = FALSE WHERE id = 1");
        mvc.perform(get("/api/workshops")).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().json("[]"));
    }
}
