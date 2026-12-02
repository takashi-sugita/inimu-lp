package com.inimu.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 専用DBでセッションと登録の実際の境界を検証する。 */
@SpringBootTest
@AutoConfigureMockMvc
class ReservationIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    private record Browser(MockHttpSession session, String csrf) { }

    private Browser browser() throws Exception {
        MvcResult result = mvc.perform(get("/api/csrf")).andExpect(status().isOk()).andReturn();
        return new Browser((MockHttpSession) result.getRequest().getSession(false), json.readTree(result.getResponse().getContentAsString()).get("token").asText());
    }

    private String input() throws Exception {
        return json.writeValueAsString(java.util.Map.of("workshopId", 1, "date", LocalDate.now(ZoneId.of("Asia/Tokyo")).plusDays(3).toString(),
                "time", "23:17", "people", 2, "name", " 架空花子 ", "email", "demo@example.com"));
    }

    private String confirm(Browser browser) throws Exception {
        MvcResult result = mvc.perform(post("/api/reservations/confirm").session(browser.session()).header("X-CSRF-TOKEN", browser.csrf())
                .contentType(MediaType.APPLICATION_JSON).content(input())).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.name").value("架空花子")).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("draftToken").asText();
    }

    private String tokenJson(String token) throws Exception { return json.writeValueAsString(java.util.Map.of("draftToken", token)); }

    @Test
    void confirmationRegistrationReplayCompletionAndClear() throws Exception {
        Browser b = browser();
        mvc.perform(get("/api/reservations/draft").session(b.session())).andExpect(status().isNotFound());
        mvc.perform(get("/api/reservations/completed").session(b.session())).andExpect(status().isNotFound());
        String token = confirm(b);
        mvc.perform(get("/api/reservations/draft").session(b.session())).andExpect(status().isOk()).andExpect(jsonPath("$.draftToken").value(token));
        MvcResult created = mvc.perform(post("/api/reservations").session(b.session()).header("X-CSRF-TOKEN", b.csrf())
                .contentType(MediaType.APPLICATION_JSON).content(tokenJson(token)))
                .andExpect(status().isCreated()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.workshopName").value("調香ワークショップ"))
                .andExpect(jsonPath("$.time").value("23:17"))
                .andExpect(jsonPath("$.createdAt").value(org.hamcrest.Matchers.endsWith("+09:00")))
                .andExpect(jsonPath("$.draftToken").doesNotExist()).andReturn();
        JsonNode response = json.readTree(created.getResponse().getContentAsString());
        long id = response.get("id").asLong();
        // 確定済みの再送は希望日が経過しても再検証・再INSERTしない。
        jdbc.update("UPDATE reservations SET `date` = '2001-01-01' WHERE id = ?", id);
        mvc.perform(post("/api/reservations").session(b.session()).header("X-CSRF-TOKEN", b.csrf())
                .contentType(MediaType.APPLICATION_JSON).content(tokenJson(token))).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservations WHERE draft_token = ?", Integer.class, token)).isEqualTo(1);
        mvc.perform(get("/api/reservations/completed").session(b.session())).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
        mvc.perform(delete("/api/reservations/draft").session(b.session()).header("X-CSRF-TOKEN", b.csrf()))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(get("/api/reservations/completed").session(b.session())).andExpect(status().isNotFound());
        mvc.perform(post("/api/reservations").session(b.session()).header("X-CSRF-TOKEN", b.csrf())
                .contentType(MediaType.APPLICATION_JSON).content(tokenJson(token))).andExpect(status().isConflict());
    }

    @Test
    void oldAndOtherSessionTokensAreRejectedAndIndependentDuplicatesAllowed() throws Exception {
        Browser one = browser();
        Browser two = browser();
        String old = confirm(one);
        String current = confirm(one);
        assertThat(current).isNotEqualTo(old);
        mvc.perform(post("/api/reservations").session(one.session()).header("X-CSRF-TOKEN", one.csrf())
                .contentType(MediaType.APPLICATION_JSON).content(tokenJson(old))).andExpect(status().isConflict());
        mvc.perform(post("/api/reservations").session(two.session()).header("X-CSRF-TOKEN", two.csrf())
                .contentType(MediaType.APPLICATION_JSON).content(tokenJson(current))).andExpect(status().isConflict());
        String other = confirm(two);
        MvcResult first = mvc.perform(post("/api/reservations").session(one.session()).header("X-CSRF-TOKEN", one.csrf())
                .contentType(MediaType.APPLICATION_JSON).content(tokenJson(current))).andExpect(status().isCreated()).andReturn();
        MvcResult second = mvc.perform(post("/api/reservations").session(two.session()).header("X-CSRF-TOKEN", two.csrf())
                .contentType(MediaType.APPLICATION_JSON).content(tokenJson(other))).andExpect(status().isCreated()).andReturn();
        assertThat(json.readTree(first.getResponse().getContentAsString()).get("id").asLong())
                .isNotEqualTo(json.readTree(second.getResponse().getContentAsString()).get("id").asLong());
    }

    @Test
    void deletedCompletionAndDisabledWorkshopDoNotCreateReservations() throws Exception {
        Browser a = browser();
        String token = confirm(a);
        MvcResult created = mvc.perform(post("/api/reservations").session(a.session()).header("X-CSRF-TOKEN", a.csrf())
                .contentType(MediaType.APPLICATION_JSON).content(tokenJson(token))).andExpect(status().isCreated()).andReturn();
        long id = json.readTree(created.getResponse().getContentAsString()).get("id").asLong();
        jdbc.update("DELETE FROM reservations WHERE id = ?", id);
        mvc.perform(get("/api/reservations/completed").session(a.session())).andExpect(status().isNotFound());
        mvc.perform(post("/api/reservations").session(a.session()).header("X-CSRF-TOKEN", a.csrf())
                .contentType(MediaType.APPLICATION_JSON).content(tokenJson(token))).andExpect(status().isConflict());
        Browser b = browser();
        String pending = confirm(b);
        try {
            jdbc.update("UPDATE workshops SET active = FALSE WHERE id = 1");
            mvc.perform(post("/api/reservations").session(b.session()).header("X-CSRF-TOKEN", b.csrf())
                    .contentType(MediaType.APPLICATION_JSON).content(tokenJson(pending))).andExpect(status().isConflict());
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservations WHERE draft_token = ?", Integer.class, pending)).isZero();
            mvc.perform(get("/api/reservations/draft").session(b.session())).andExpect(status().isOk());
        } finally { jdbc.update("UPDATE workshops SET active = TRUE WHERE id = 1"); }
    }

    @Test
    void concurrentRequestsWithSameTokenCreateOnlyOneRow() throws Exception {
        Browser b = browser();
        String token = confirm(b);
        String body = tokenJson(token);
        CountDownLatch start = new CountDownLatch(1);
        List<Integer> statuses = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(2)) {
            var futures = java.util.stream.IntStream.range(0, 2).mapToObj(i -> pool.submit(() -> {
                start.await();
                return mvc.perform(post("/api/reservations").session(b.session()).header("X-CSRF-TOKEN", b.csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse().getStatus();
            })).toList();
            start.countDown();
            for (var future : futures) statuses.add(future.get());
        }
        assertThat(statuses).containsExactlyInAnyOrder(201, 200);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservations WHERE draft_token = ?", Integer.class, token)).isEqualTo(1);
    }

    @Test
    void invalidInputAndCsrfDoNotCreateDraft() throws Exception {
        Browser b = browser();
        mvc.perform(post("/api/reservations/confirm").session(b.session()).contentType(MediaType.APPLICATION_JSON).content(input()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/reservations/confirm").session(b.session()).header("X-CSRF-TOKEN", b.csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"people\":1.5}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mvc.perform(get("/api/reservations/draft").session(b.session())).andExpect(status().isNotFound());
    }

    @Test
    void clearingDraftPreservesAdminAuthentication() throws Exception {
        Browser b = browser();
        confirm(b);
        mvc.perform(post("/api/admin/login").session(b.session()).header("X-CSRF-TOKEN", b.csrf())
                .param("username", "InitialTestAdmin").param("password", "initial-test-password"))
                .andExpect(status().isNoContent());
        MvcResult csrfResult = mvc.perform(get("/api/csrf").session(b.session())).andExpect(status().isOk()).andReturn();
        String csrf = json.readTree(csrfResult.getResponse().getContentAsString()).get("token").asText();
        mvc.perform(delete("/api/reservations/draft").session(b.session()).header("X-CSRF-TOKEN", csrf)).andExpect(status().isNoContent());
        assertThat(b.session().getAttribute("SPRING_SECURITY_CONTEXT")).isNotNull();
        mvc.perform(get("/api/admin/reservations").session(b.session())).andExpect(status().isOk());
        mvc.perform(get("/api/reservations/draft").session(b.session())).andExpect(status().isNotFound());
    }
}
