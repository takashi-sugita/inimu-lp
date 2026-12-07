package com.inimu.security;

import com.inimu.entity.Admin;
import com.inimu.mapper.AdminMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuditSecurityCoverageTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired AdminMapper admins;
    @Autowired PasswordEncoder encoder;
    String snapshot() {
        jdbc.execute("SET SESSION group_concat_max_len=1000000");
        return jdbc.queryForObject("SELECT CONCAT_WS(':'," +
            "(SELECT COALESCE(SHA2(GROUP_CONCAT(CONCAT_WS('|',id,name,price,duration_minutes,fragrance_choices,selected_fragrances,take_home,location,active,created_at,updated_at) ORDER BY id),256),'empty') FROM workshops)," +
            "(SELECT COALESCE(SHA2(GROUP_CONCAT(CONCAT_WS('|',id,workshop_id,`date`,`time`,people,name,email,draft_token,version,created_at,updated_at) ORDER BY id),256),'empty') FROM reservations)," +
            "(SELECT COALESCE(SHA2(GROUP_CONCAT(CONCAT_WS('|',id,username,password_hash,role,enabled,created_at,updated_at) ORDER BY id),256),'empty') FROM admins))", String.class);
    }

    @Test
    void invalidLoginsHaveSameMessage() throws Exception {
        Admin item = new Admin(); item.setUsername("AuditDisabledAdmin"); item.setPasswordHash(encoder.encode("audit-test-password"));
        item.setRole("ROLE_ADMIN"); item.setEnabled(false); admins.insert(item);
        String a = mvc.perform(post("/api/admin/login").with(csrf()).param("username","InitialTestAdmin").param("password","wrong"))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String b = mvc.perform(post("/api/admin/login").with(csrf()).param("username","AuditAbsentAdmin").param("password","wrong"))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String c = mvc.perform(post("/api/admin/login").with(csrf()).param("username","AuditDisabledAdmin").param("password","audit-test-password"))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        assertThat(a).isEqualTo(b).isEqualTo(c);
    }

    @Test
    void managementUrlsRequireAuthenticationAndRole() throws Exception {
        for (String path : new String[]{"/admin/reservations", "/admin/reservations/1", "/admin/reservations/1/edit"})
            mvc.perform(get(path)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/admin/login"));
        mvc.perform(get("/api/admin/reservations")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/reservations/1")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/admin/reservations/1").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/admin/reservations/1").with(csrf()).param("version","0")).andExpect(status().isUnauthorized());
        String before=snapshot();
        mvc.perform(get("/api/admin/reservations").with(user("audit").roles("USER"))).andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/reservations/1").with(user("audit").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/admin/reservations/1").with(user("audit").roles("USER")).with(csrf()).param("version","0")).andExpect(status().isForbidden());
        assertThat(snapshot()).isEqualTo(before);
    }

    @Test
    void allMutationsRejectMissingAndInvalidCsrf() throws Exception {
        String before=snapshot();
        MockHttpSession session=new MockHttpSession();
        String markerKey="com.inimu.service.ReservationWorkflowService.draft";
        session.setAttribute(markerKey,"unchanged-marker");
        for (boolean invalid : new boolean[]{false,true}) {
            var postConfirm=post("/api/reservations/confirm"); var postRegister=post("/api/reservations");
            var deleteDraft=delete("/api/reservations/draft"); var login=post("/api/admin/login");
            var logout=post("/api/admin/logout").with(user("audit").roles("ADMIN"));
            var update=put("/api/admin/reservations/1").with(user("audit").roles("ADMIN"));
            var remove=delete("/api/admin/reservations/1").with(user("audit").roles("ADMIN"));
            for (var req : new org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder[]{postConfirm,postRegister,deleteDraft,login,logout,update,remove}) {
                req.session(session);
                if (invalid) req.with(csrf().useInvalidToken());
                mvc.perform(req).andExpect(status().isForbidden());
            }
        }
        assertThat(snapshot()).isEqualTo(before);
        assertThat(session.getAttribute(markerKey)).isEqualTo("unchanged-marker");
    }
}
