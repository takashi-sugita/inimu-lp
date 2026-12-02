package com.inimu.service;

import com.inimu.dto.ReservationInput;
import com.inimu.dto.ReservationResponse;
import com.inimu.entity.Reservation;
import com.inimu.exception.ResourceNotFoundException;
import com.inimu.mapper.ReservationMapper;
import com.inimu.validation.ReservationValidator;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockHttpSession;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReservationWorkflowServiceTest {
    @Test
    void failureKeepsDraftAndRetryCanRecoverACommittedReservation() {
        ReservationValidator validator = mock(ReservationValidator.class);
        ReservationPersistenceService persistence = mock(ReservationPersistenceService.class);
        ReservationMapper mapper = mock(ReservationMapper.class);
        ReservationResponseFactory responses = mock(ReservationResponseFactory.class);
        when(validator.validateInput(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(validator.validateDraftToken(any())).thenAnswer(invocation -> UUID.fromString(invocation.getArgument(0)));
        ReservationWorkflowService service = new ReservationWorkflowService(validator, persistence, mapper, responses);
        MockHttpSession session = new MockHttpSession();
        var draft = service.confirm(session, new ReservationInput(1L, "2030-01-01", "13:00", 1, "名", "demo@example.com"));
        when(persistence.create(any())).thenThrow(new DataAccessResourceFailureException("test failure"));
        assertThatThrownBy(() -> service.register(session, draft.draftToken())).isInstanceOf(DataAccessResourceFailureException.class);
        assertThat(service.draft(session)).isEqualTo(draft);
        assertThatThrownBy(() -> service.completed(session)).isInstanceOf(ResourceNotFoundException.class);

        // 応答前にコミットだけが完了した場合を再現し、次回は再INSERTせず回復する。
        Reservation saved = new Reservation();
        saved.setId(99L);
        when(mapper.findByDraftToken(draft.draftToken())).thenReturn(saved);
        ReservationResponse response = new ReservationResponse(99L, 1L, "体験", "2030-01-01", "13:00", 1, "名", "demo@example.com", "", "", 0);
        when(responses.from(saved)).thenReturn(response);
        assertThat(service.register(session, draft.draftToken()).created()).isFalse();
        assertThat(service.completed(session)).isEqualTo(response);
        verify(persistence, times(1)).create(any());
    }
}
