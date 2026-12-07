package com.inimu.mapper;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.*;

/** Direct constraint checks against the isolated test MySQL. */
@SpringBootTest
@Transactional
class AuditConstraintsTest {
    @Autowired JdbcTemplate jdbc;

    @Test
    void invalidVersionTimePriceAndSelectionAreRejected() {
        String token = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO reservations (workshop_id, `date`, `time`, people, name, email, draft_token) VALUES (1,'2038-01-02','12:00:00',1,'Sample','demo@example.com',?)", token);
        assertThatThrownBy(() -> jdbc.update("UPDATE reservations SET version=-1 WHERE draft_token=?", token)).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE reservations SET `time`='24:00:00' WHERE draft_token=?", token)).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE workshops SET price=-1 WHERE id=1")).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE workshops SET selected_fragrances=fragrance_choices+1 WHERE id=1")).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThat(jdbc.queryForObject("SELECT version FROM reservations WHERE draft_token=?", Integer.class, token)).isZero();
        assertThat(jdbc.queryForObject("SELECT price FROM workshops WHERE id=1", Integer.class)).isEqualTo(5500);
    }

    @Test
    void duplicateAdminUsernameAndNullRequiredValuesAreRejected() {
        assertThatThrownBy(() -> jdbc.update("INSERT INTO admins (username,password_hash,role,enabled) SELECT username,password_hash,role,enabled FROM admins LIMIT 1")).isInstanceOf(org.springframework.dao.DataAccessException.class);
        for (String column : new String[]{"workshop_id", "date", "time", "people", "name", "email", "draft_token"}) {
            String token=UUID.randomUUID().toString();
            jdbc.update("INSERT INTO reservations (workshop_id, `date`, `time`, people, name, email, draft_token) VALUES (1,'2038-01-02','12:00:00',1,'Sample','demo@example.com',?)", token);
            assertThatThrownBy(() -> jdbc.update("UPDATE reservations SET `" + column + "`=NULL WHERE draft_token=?", token)).as(column).isInstanceOf(org.springframework.dao.DataAccessException.class);
        }
    }
}
