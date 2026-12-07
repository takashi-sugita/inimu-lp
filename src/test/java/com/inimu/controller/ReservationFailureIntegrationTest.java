package com.inimu.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.inimu.mapper.ReservationMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 日付経過とINSERT後の障害を専用DBで再現する。 */
@SpringBootTest
@AutoConfigureMockMvc
class ReservationFailureIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean Clock clock;
    @MockitoSpyBean ReservationMapper mapper;
    private record Browser(MockHttpSession session, String csrf, String token) { }

    @BeforeEach
    void setupClock() {
        Clock start = Clock.fixed(Instant.parse("2026-12-31T15:00:00Z"), ZoneOffset.UTC);
        when(clock.withZone(any(ZoneId.class))).thenAnswer(inv -> start.withZone(inv.getArgument(0)));
        when(clock.instant()).thenReturn(start.instant());
    }

    private Browser draft() throws Exception {
        MvcResult csrf = mvc.perform(get("/api/csrf")).andExpect(status().isOk()).andReturn();
        MockHttpSession session = (MockHttpSession) csrf.getRequest().getSession(false);
        String value = json.readTree(csrf.getResponse().getContentAsString()).get("token").asText();
        String body = json.writeValueAsString(Map.of("workshopId", 1, "date", "2027-01-02", "time", "13:00",
                "people", 1, "name", "サンプル花子", "email", "demo@example.com"));
        MvcResult result = mvc.perform(post("/api/reservations/confirm").session(session).header("X-CSRF-TOKEN", value)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk()).andReturn();
        return new Browser(session, value, json.readTree(result.getResponse().getContentAsString()).get("draftToken").asText());
    }

    private String requestBody(Browser browser) throws Exception { return json.writeValueAsString(Map.of("draftToken", browser.token())); }

    @Test
    void datePassingAfterConfirmationRequiresReconfirmation() throws Exception {
        Browser browser = draft();
        Clock next = Clock.fixed(Instant.parse("2027-01-01T15:00:00Z"), ZoneOffset.UTC);
        when(clock.withZone(any(ZoneId.class))).thenAnswer(inv -> next.withZone(inv.getArgument(0)));
        mvc.perform(post("/api/reservations").session(browser.session()).header("X-CSRF-TOKEN", browser.csrf())
                .contentType(MediaType.APPLICATION_JSON).content(requestBody(browser))).andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservations WHERE draft_token = ?", Integer.class, browser.token())).isZero();
        mvc.perform(get("/api/reservations/draft").session(browser.session())).andExpect(status().isOk());
    }

    @Test
    void failureAfterInsertRollsBackAndKeepsDraftForRetry() throws Exception {
        Browser browser = draft();
        doThrow(new DataAccessResourceFailureException("simulated database failure")).when(mapper).findById(anyLong());
        mvc.perform(post("/api/reservations").session(browser.session()).header("X-CSRF-TOKEN", browser.csrf())
                .contentType(MediaType.APPLICATION_JSON).content(requestBody(browser)))
                .andExpect(status().isInternalServerError()).andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservations WHERE draft_token = ?", Integer.class, browser.token())).isZero();
        mvc.perform(get("/api/reservations/draft").session(browser.session())).andExpect(status().isOk());
        mvc.perform(get("/api/reservations/completed").session(browser.session())).andExpect(status().isNotFound());
        reset(mapper);
        mvc.perform(post("/api/reservations").session(browser.session()).header("X-CSRF-TOKEN", browser.csrf())
                .contentType(MediaType.APPLICATION_JSON).content(requestBody(browser))).andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservations WHERE draft_token = ?", Integer.class, browser.token())).isEqualTo(1);
    }
}
