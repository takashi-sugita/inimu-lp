package com.inimu.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 開発DBとは分離したMySQLで管理APIと競合を検証する。 */
@SpringBootTest
@AutoConfigureMockMvc
class AdminReservationIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;

    private long insert(String date, String time) {
        String token = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO reservations (workshop_id, `date`, `time`, people, name, email, draft_token, created_at) VALUES (1, ?, ?, 1, ?, ?, ?, '2000-01-01 00:00:00')",
                date, time, "テスト名", "demo@example.com", token);
        return jdbc.queryForObject("SELECT id FROM reservations WHERE draft_token = ?", Long.class, token);
    }

    private String updateBody(int version) throws Exception {
        return json.writeValueAsString(Map.of("date", LocalDate.now(ZoneId.of("Asia/Tokyo")).plusDays(40).toString(),
                "time", "23:17", "people", 10, "name", "  架空名  ", "email", "demo@EXAMPLE.COM", "version", version));
    }

    private List<Long> ids(MvcResult result) throws Exception {
        List<Long> ids = new ArrayList<>();
        for (JsonNode node : json.readTree(result.getResponse().getContentAsString())) ids.add(node.get("id").asLong());
        return ids;
    }

    @Test
    void authorizationAndCsrfAreIndependentlyEnforced() throws Exception {
        mvc.perform(get("/api/admin/reservations")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mvc.perform(get("/api/admin/reservations").with(user("viewer").roles("USER")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(put("/api/admin/reservations/1").with(user("admin").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(updateBody(0))).andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/reservations/1").with(user("viewer").roles("USER")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(updateBody(0))).andExpect(status().isForbidden());
    }

    @Test
    @Transactional
    void searchSortAndDetail() throws Exception {
        long first = insert("2036-05-05", "12:00:00");
        long second = insert("2036-05-05", "12:00:00");
        long third = insert("2036-05-05", "13:00:00");
        MvcResult asc = mvc.perform(get("/api/admin/reservations").with(user("admin").roles("ADMIN"))
                .param("date", "2036-05-05").param("sort", "date").param("direction", "asc"))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store")).andReturn();
        assertThat(ids(asc).stream().filter(id -> List.of(first, second, third).contains(id)).toList()).containsExactly(second, first, third);
        MvcResult desc = mvc.perform(get("/api/admin/reservations").with(user("admin").roles("ADMIN"))
                .param("date", "2036-05-05").param("sort", "date").param("direction", "desc")).andExpect(status().isOk()).andReturn();
        assertThat(ids(desc).stream().filter(id -> List.of(first, second, third).contains(id)).toList()).containsExactly(third, second, first);
        MvcResult tied = mvc.perform(get("/api/admin/reservations").with(user("admin").roles("ADMIN"))
                .param("date", "2036-05-05").param("sort", "createdAt").param("direction", "asc")).andExpect(status().isOk()).andReturn();
        assertThat(ids(tied).stream().filter(id -> List.of(first, second, third).contains(id)).toList()).containsExactly(third, second, first);
        MvcResult defaults = mvc.perform(get("/api/admin/reservations").with(user("admin").roles("ADMIN"))
                .param("date", "2036-05-05")).andExpect(status().isOk()).andReturn();
        assertThat(ids(defaults).stream().filter(id -> List.of(first, second, third).contains(id)).toList()).containsExactly(third, second, first);
        mvc.perform(get("/api/admin/reservations").with(user("admin").roles("ADMIN"))
                .param("id", Long.toString(first)).param("date", "2036-05-06")).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/api/admin/reservations/{id}", first).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.workshopName").value("調香ワークショップ"))
                .andExpect(jsonPath("$.createdAt").value(org.hamcrest.Matchers.endsWith("+09:00")))
                .andExpect(jsonPath("$.draftToken").doesNotExist());
    }

    @Test
    void updateDeleteAndConflictStatus() throws Exception {
        long id = insert("2001-01-01", "12:00:00");
        mvc.perform(put("/api/admin/reservations/{id}", id).with(user("admin").roles("ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(updateBody(0)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.name").value("架空名")).andExpect(jsonPath("$.workshopId").value(1));
        mvc.perform(put("/api/admin/reservations/{id}", id).with(user("admin").roles("ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(updateBody(0))).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONFLICT"));
        mvc.perform(delete("/api/admin/reservations/{id}", id).with(user("admin").roles("ADMIN")).with(csrf()).param("version", "0"))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/admin/reservations/{id}", id).with(user("admin").roles("ADMIN")).with(csrf()).param("version", "1"))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(get("/api/admin/reservations/{id}", id).with(user("admin").roles("ADMIN"))).andExpect(status().isNotFound());
        mvc.perform(put("/api/admin/reservations/{id}", id).with(user("admin").roles("ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(updateBody(1))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/admin/reservations/{id}", id).with(user("admin").roles("ADMIN")).with(csrf()).param("version", "1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidSearchIdsVersionsAndInputReturn400() throws Exception {
        mvc.perform(get("/api/admin/reservations").with(user("admin").roles("ADMIN")).param("id", "0")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/reservations").with(user("admin").roles("ADMIN")).param("id", "999999999999999999999999")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/reservations").with(user("admin").roles("ADMIN")).param("date", "2027-02-29")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/reservations").with(user("admin").roles("ADMIN")).param("sort", "id")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/reservations").with(user("admin").roles("ADMIN")).param("direction", "ASC")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/reservations/abc").with(user("admin").roles("ADMIN"))).andExpect(status().isBadRequest());
        mvc.perform(delete("/api/admin/reservations/1").with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isBadRequest());
        mvc.perform(delete("/api/admin/reservations/1").with(user("admin").roles("ADMIN")).with(csrf()).param("version", "-1")).andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/reservations/1").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"date\":\"2000-01-01\",\"time\":\"12:00\",\"people\":1,\"name\":\"名\",\"email\":\"demo@example.com\",\"version\":0}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.date").exists());
        mvc.perform(put("/api/admin/reservations/1").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"people\":1.5,\"version\":0}")).andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/reservations/1").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"people\":1,\"version\":\"0\"}")).andExpect(status().isBadRequest());
    }

    @Test
    void simultaneousUpdatesAndDeletesUseCurrentDatabaseState() throws Exception {
        long id = insert("2036-05-06", "12:00:00");
        String body = updateBody(0);
        CountDownLatch start = new CountDownLatch(1);
        List<Integer> updateStatuses = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var jobs = java.util.stream.IntStream.range(0, 2).mapToObj(i -> pool.submit(() -> {
                start.await();
                return mvc.perform(put("/api/admin/reservations/{id}", id).with(user("admin").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse().getStatus();
            })).toList();
            start.countDown();
            for (var job : jobs) updateStatuses.add(job.get());
        }
        assertThat(updateStatuses).containsExactlyInAnyOrder(200, 409);
        CountDownLatch deleteStart = new CountDownLatch(1);
        List<Integer> deleteStatuses = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var jobs = java.util.stream.IntStream.range(0, 2).mapToObj(i -> pool.submit(() -> {
                deleteStart.await();
                return mvc.perform(delete("/api/admin/reservations/{id}", id).with(user("admin").roles("ADMIN")).with(csrf())
                        .param("version", "1")).andReturn().getResponse().getStatus();
            })).toList();
            deleteStart.countDown();
            for (var job : jobs) deleteStatuses.add(job.get());
        }
        assertThat(deleteStatuses).containsExactlyInAnyOrder(204, 404);
    }

    @Test
    void simultaneousUpdateAndDeleteCannotBothSucceed() throws Exception {
        long id = insert("2036-05-07", "12:00:00");
        String body = updateBody(0);
        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var update = pool.submit(() -> {
                start.await();
                return mvc.perform(put("/api/admin/reservations/{id}", id).with(user("admin").roles("ADMIN")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse().getStatus();
            });
            var deletion = pool.submit(() -> {
                start.await();
                return mvc.perform(delete("/api/admin/reservations/{id}", id).with(user("admin").roles("ADMIN")).with(csrf())
                        .param("version", "0")).andReturn().getResponse().getStatus();
            });
            start.countDown();
            int updated = update.get();
            int deleted = deletion.get();
            assertThat((updated == 200 && deleted == 409) || (updated == 404 && deleted == 204)).isTrue();
        }
    }
}
