package com.inimu.mapper;

import java.util.UUID;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** APIを通さない書き込みでも、MySQLの制約が不正データを防ぐことを確認する。 */
@SpringBootTest
@Transactional
class DatabaseConstraintIntegrationTest {
    @Autowired JdbcTemplate jdbc;

    private void insert(long workshopId, int people, String token) {
        jdbc.update("INSERT INTO reservations (workshop_id, `date`, `time`, people, name, email, draft_token) VALUES (?, '2038-01-02', '12:00:00', ?, 'Test Sample', 'shared@example.com', ?)", workshopId, people, token);
    }

    @Test
    void foreignKeyAndPeopleCheckRejectInvalidValues() {
        assertThatThrownBy(() -> insert(999999, 1, UUID.randomUUID().toString())).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insert(1, 0, UUID.randomUUID().toString())).isInstanceOfSatisfying(DataAccessException.class,
                ex -> assertThat(((SQLException) ex.getMostSpecificCause()).getErrorCode()).isEqualTo(3819));
        assertThatThrownBy(() -> insert(1, 11, UUID.randomUUID().toString())).isInstanceOfSatisfying(DataAccessException.class,
                ex -> assertThat(((SQLException) ex.getMostSpecificCause()).getErrorCode()).isEqualTo(3819));
        insert(1, 1, UUID.randomUUID().toString());
        insert(1, 10, UUID.randomUUID().toString());
    }

    @Test
    void draftTokenIsUniqueButDuplicateEmailsAreAllowed() {
        String token = UUID.randomUUID().toString();
        insert(1, 1, token);
        assertThatThrownBy(() -> insert(1, 1, token)).isInstanceOf(DataIntegrityViolationException.class);
        insert(1, 1, UUID.randomUUID().toString());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservations WHERE draft_token = ?", Integer.class, token)).isEqualTo(1);
    }
}
