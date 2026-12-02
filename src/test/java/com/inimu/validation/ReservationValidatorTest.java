package com.inimu.validation;

import com.inimu.dto.ReservationInput;
import com.inimu.dto.ReservationUpdateRequest;
import com.inimu.entity.Workshop;
import com.inimu.exception.BusinessValidationException;
import com.inimu.mapper.WorkshopMapper;
import jakarta.validation.Validation;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReservationValidatorTest {
    private WorkshopMapper workshops;
    private ReservationValidator validator;

    @BeforeEach
    void setup() {
        workshops = mock(WorkshopMapper.class);
        when(workshops.findById(1L)).thenReturn(new Workshop());
        // UTCでは12月31日だが、JSTでは翌年1月1日。
        Clock clock = Clock.fixed(Instant.parse("2026-12-31T15:00:00Z"), ZoneOffset.UTC);
        validator = new ReservationValidator(Validation.buildDefaultValidatorFactory().getValidator(), workshops, clock);
    }

    private ReservationInput input(String date, String time, Integer people, String name, String email) {
        return new ReservationInput(1L, date, time, people, name, email);
    }

    private void invalidField(ReservationInput input, String field) {
        assertThatThrownBy(() -> validator.validateInput(input)).isInstanceOfSatisfying(BusinessValidationException.class,
                ex -> assertThat(ex.getFieldErrors()).containsKey(field));
    }

    @Test
    void validOrdinaryInputIsNotRestrictedToSampleRange() {
        ReservationInput result = validator.validateInput(input("2027-03-02", "23:59", 10, "  架空名  ", "test@EXAMPLE.COM"));
        assertThat(result.name()).isEqualTo("架空名");
        assertThat(validator.validateInput(input("2027-01-02", "00:01", 1, "名", "demo@example.com"))).isNotNull();
    }

    @Test
    void validatesJstDatesTimesAndPeople() {
        invalidField(input("2027-01-01", "13:00", 1, "名", "a@example.com"), "date");
        invalidField(input("2026-12-31", "13:00", 1, "名", "a@example.com"), "date");
        invalidField(input("2027-02-29", "13:00", 1, "名", "a@example.com"), "date");
        invalidField(input("2027-1-02", "13:00", 1, "名", "a@example.com"), "date");
        invalidField(input("2027-01-02", "24:00", 1, "名", "a@example.com"), "time");
        invalidField(input("2027-01-02", "13:00:00", 1, "名", "a@example.com"), "time");
        invalidField(input("2027-01-02", "13:00", 0, "名", "a@example.com"), "people");
        invalidField(input("2027-01-02", "13:00", 11, "名", "a@example.com"), "people");
        invalidField(input("2027-01-02", "13:00", null, "名", "a@example.com"), "people");
    }

    @Test
    void validatesNamesEmailsAndActiveWorkshop() {
        invalidField(input("2027-01-02", "13:00", 1, "   ", "a@example.com"), "name");
        invalidField(input("2027-01-02", "13:00", 1, "あ".repeat(81), "a@example.com"), "name");
        invalidField(input("2027-01-02", "13:00", 1, "名", "a@example.com.evil"), "email");
        invalidField(input("2027-01-02", "13:00", 1, "名", "a b@example.com"), "email");
        invalidField(input("2027-01-02", "13:00", 1, "名", "a".repeat(243) + "@example.com"), "email");
        when(workshops.findById(1L)).thenReturn(null);
        invalidField(input("2027-01-02", "13:00", 1, "名", "a@example.com"), "workshopId");
    }

    @Test
    void validatesUpdateSearchTokenAndVersion() {
        assertThat(validator.validateUpdate(new ReservationUpdateRequest("2027-01-02", "12:17", 1, " 名 ", "a@example.com", 0)).name()).isEqualTo("名");
        assertThatThrownBy(() -> validator.validateUpdate(new ReservationUpdateRequest("2027-01-01", "12:17", 1, "名", "a@example.com", 0))).isInstanceOf(BusinessValidationException.class);
        assertThatThrownBy(() -> validator.validateUpdate(new ReservationUpdateRequest("2027-01-02", "12:17", 1, "名", "a@example.com", null))).isInstanceOf(BusinessValidationException.class);
        validator.validateSearch(1L, "2000-02-29", "date", "asc");
        assertThatThrownBy(() -> validator.validateSearch(0L, "2027-02-29", "wrong", "wrong")).isInstanceOf(BusinessValidationException.class);
        assertThatThrownBy(() -> validator.validateIdAndVersion(1L, null)).isInstanceOf(BusinessValidationException.class);
        assertThat(validator.validateDraftToken("123e4567-e89b-12d3-a456-426614174000")).isNotNull();
        assertThatThrownBy(() -> validator.validateDraftToken("1-1-1-1-1")).isInstanceOf(BusinessValidationException.class);
    }

    @Test
    void validatesPasswordUtf8Bytes() {
        AdminCredentialsValidator credentials = new AdminCredentialsValidator();
        credentials.validate("Admin", "あ".repeat(24));
        assertThatThrownBy(() -> credentials.validate("Admin", "あ".repeat(25))).isInstanceOf(BusinessValidationException.class);
        assertThatThrownBy(() -> credentials.validate("", "x")).isInstanceOf(BusinessValidationException.class);
    }
}
