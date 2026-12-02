package com.inimu.mapper;

import com.inimu.entity.Admin;
import com.inimu.entity.Reservation;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.assertThat;

/** 専用MySQLでMapperとDBの対応を検証し、テストの変更はロールバックする。 */
@SpringBootTest
@Transactional
class MapperIntegrationTest {
    @Autowired WorkshopMapper workshops;
    @Autowired ReservationMapper reservations;
    @Autowired AdminMapper admins;

    @Test
    void reservationCrudAndSearchUseGeneratedKeyAndVersion() {
        assertThat(workshops.findActive()).hasSize(1);
        assertThat(workshops.findById(1).getName()).isEqualTo("調香ワークショップ");
        assertThat(workshops.findById(99999)).isNull();
        Reservation item = new Reservation();
        item.setWorkshopId(1L);
        item.setDate(LocalDate.of(2030, 2, 3));
        item.setTime(LocalTime.of(13, 27));
        item.setPeople(2);
        item.setName("サンプル花子");
        item.setEmail("demo@example.com");
        item.setDraftToken(UUID.randomUUID().toString());
        assertThat(reservations.insert(item)).isEqualTo(1);
        assertThat(item.getId()).isNotNull();
        Reservation found = reservations.findByDraftToken(item.getDraftToken());
        assertThat(found.getWorkshopName()).isEqualTo("調香ワークショップ");
        assertThat(found.getTime()).isEqualTo(LocalTime.of(13, 27));
        assertThat(reservations.search(item.getId(), item.getDate(), "date", "asc")).hasSize(1);
        assertThat(reservations.search(item.getId(), item.getDate().plusDays(1), "createdAt", "desc")).isEmpty();
        found.setPeople(3);
        assertThat(reservations.update(found)).isEqualTo(1);
        assertThat(reservations.update(found)).isZero();
        assertThat(reservations.findByIdForUpdate(item.getId()).getVersion()).isEqualTo(1);
        assertThat(reservations.delete(item.getId(), 0)).isZero();
        assertThat(reservations.delete(item.getId(), 1)).isEqualTo(1);
        assertThat(reservations.findById(item.getId())).isNull();
    }

    @Test
    void adminLookupDistinguishesCaseAndDisabledAccounts() {
        Admin item = new Admin();
        item.setUsername("MapperTest");
        item.setPasswordHash("test-hash");
        item.setRole("ROLE_ADMIN");
        item.setEnabled(false);
        assertThat(admins.insert(item)).isEqualTo(1);
        assertThat(item.getId()).isNotNull();
        assertThat(admins.findByUsername("MapperTest")).isNull();
        assertThat(admins.findAnyByUsername("MapperTest")).isNotNull();
        assertThat(admins.findAnyByUsername("mappertest")).isNull();
    }
}
