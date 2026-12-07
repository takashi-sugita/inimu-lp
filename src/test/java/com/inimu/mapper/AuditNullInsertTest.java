package com.inimu.mapper;

import java.util.LinkedHashMap;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class AuditNullInsertTest {
    @Autowired JdbcTemplate jdbc;
    void check(String table, LinkedHashMap<String,String> fields) {
        for (String target : fields.keySet()) {
            var columns=String.join(",", fields.keySet().stream().map(x -> "`"+x+"`").toList());
            var values=String.join(",", fields.entrySet().stream().map(x -> x.getKey().equals(target) ? "NULL" : x.getValue()).toList());
            assertThatThrownBy(() -> jdbc.update("INSERT INTO " + table + " (" + columns + ") VALUES (" + values + ")"))
                    .as(table + "." + target).isInstanceOf(DataIntegrityViolationException.class);
        }
    }
    @Test
    void requiredColumnsRejectNullOnDirectInsert() {
        var workshops=new LinkedHashMap<String,String>();
        workshops.put("name","'Audit'"); workshops.put("price","1"); workshops.put("duration_minutes","1");
        workshops.put("fragrance_choices","1"); workshops.put("selected_fragrances","1"); workshops.put("take_home","'Audit'");
        workshops.put("location","'Audit'"); workshops.put("active","1"); workshops.put("created_at","NOW()"); workshops.put("updated_at","NOW()");
        check("workshops",workshops);
        var reservations=new LinkedHashMap<String,String>();
        reservations.put("workshop_id","1"); reservations.put("date","'2038-01-02'"); reservations.put("time","'12:00:00'");
        reservations.put("people","1"); reservations.put("name","'Audit'"); reservations.put("email","'demo@example.com'");
        reservations.put("draft_token","UUID()"); reservations.put("version","0"); reservations.put("created_at","NOW()"); reservations.put("updated_at","NOW()");
        check("reservations",reservations);
        var admins=new LinkedHashMap<String,String>(); admins.put("username","CONCAT('audit',REPLACE(UUID(),'-',''))");
        admins.put("password_hash","'audit-hash'"); admins.put("role","'ROLE_ADMIN'"); admins.put("enabled","1");
        admins.put("created_at","NOW()"); admins.put("updated_at","NOW()"); check("admins",admins);
    }
}
