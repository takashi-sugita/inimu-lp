package com.inimu.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.inimu.entity.Admin;
import com.inimu.mapper.AdminMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 実フィルターを通してCSRF、認可とログイン状態を検証する。 */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AdminMapper admins;
    @Autowired PasswordEncoder encoder;

    @Test
    void publicEndpointsAndAdminAuthorization() throws Exception {
        mvc.perform(get("/index.html")).andExpect(status().isOk());
        mvc.perform(get("/api/csrf")).andExpect(status().isOk()).andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"));
        mvc.perform(get("/api/admin/reservations")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mvc.perform(get("/admin/reservations")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/admin/login"));
        mvc.perform(get("/api/admin/reservations").with(user("other").roles("USER")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(get("/admin/reservations.html").with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/login")).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(post("/api/admin/login").with(csrf().useInvalidToken())).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/logout").with(csrf())).andExpect(status().isUnauthorized());
    }

    @Test
    void adminPagesRequireRoleAndPrivateTemplatesAreNotDirectlyAccessible() throws Exception {
        mvc.perform(get("/admin/login")).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
        for (String path : new String[]{"/admin/reservations", "/admin/reservations/1", "/admin/reservations/1/edit"}) {
            mvc.perform(get(path)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/admin/login"));
            mvc.perform(get(path).with(user("viewer").roles("USER"))).andExpect(status().isForbidden());
            mvc.perform(get(path).with(user("admin").roles("ADMIN"))).andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith("text/html"))
                    .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
        }
        mvc.perform(get("/admin/reservations.html").with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin/login.html")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/admin/login.html").with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
    }

    @Test
    void csrfLoginSessionRotationAndLogout() throws Exception {
        MvcResult csrfResult = mvc.perform(get("/api/csrf")).andExpect(status().isOk()).andReturn();
        MockHttpSession session = (MockHttpSession) csrfResult.getRequest().getSession(false);
        String oldId = session.getId();
        session.setAttribute("draft-marker", "preserved");
        String token = json.readTree(csrfResult.getResponse().getContentAsString()).get("token").asText();
        mvc.perform(post("/api/admin/login").session(session).header("X-CSRF-TOKEN", token)
                .param("username", "InitialTestAdmin").param("password", "initial-test-password"))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        assertThat(session.getId()).isNotEqualTo(oldId);
        assertThat(session.getAttribute("draft-marker")).isEqualTo("preserved");
        mvc.perform(post("/api/admin/logout").session(session).header("X-CSRF-TOKEN", token)).andExpect(status().isForbidden());
        MvcResult next = mvc.perform(get("/api/csrf").session(session)).andExpect(status().isOk()).andReturn();
        String nextToken = json.readTree(next.getResponse().getContentAsString()).get("token").asText();
        assertThat(nextToken).isNotEqualTo(token);
        mvc.perform(post("/api/admin/logout").session(session).header("X-CSRF-TOKEN", nextToken))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(get("/api/admin/reservations")).andExpect(status().isUnauthorized());
    }

    @Test
    void fiveFailuresCause429AndDoNotRevealAccountExistence() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/admin/login").with(csrf()).param("username", "missing-user").param("password", "bad"))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }
        mvc.perform(post("/api/admin/login").with(csrf()).param("username", "missing-user").param("password", "bad"))
                .andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
    }

    @Test
    @Transactional
    void rejectsDisabledAdminAndDifferentCase() throws Exception {
        Admin disabled = new Admin();
        disabled.setUsername("DisabledTestAdmin");
        disabled.setPasswordHash(encoder.encode("test-disabled-password"));
        disabled.setRole("ROLE_ADMIN");
        disabled.setEnabled(false);
        admins.insert(disabled);
        mvc.perform(post("/api/admin/login").with(csrf()).param("username", "DisabledTestAdmin").param("password", "test-disabled-password"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mvc.perform(post("/api/admin/login").with(csrf()).param("username", "initialtestadmin").param("password", "initial-test-password"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }
}
