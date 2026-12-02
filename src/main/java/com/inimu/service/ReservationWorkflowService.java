package com.inimu.service;

import com.inimu.dto.DraftResponse;
import com.inimu.dto.ReservationInput;
import com.inimu.dto.ReservationResponse;
import com.inimu.entity.Reservation;
import com.inimu.exception.ConflictException;
import com.inimu.exception.ResourceNotFoundException;
import com.inimu.mapper.ReservationMapper;
import com.inimu.validation.ReservationValidator;
import jakarta.servlet.http.HttpSession;
import java.io.Serializable;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.web.util.WebUtils;

/** 同一セッションの下書きと登録済み状態を排他的に管理する。 */
@Service
public class ReservationWorkflowService {
    private static final String DRAFT = ReservationWorkflowService.class.getName() + ".draft";
    private static final String COMPLETED = ReservationWorkflowService.class.getName() + ".completed";
    private final ReservationValidator validator;
    private final ReservationPersistenceService persistence;
    private final ReservationMapper reservations;
    private final ReservationResponseFactory responses;

    public record Completion(String token, long reservationId) implements Serializable { }
    public record Registration(ReservationResponse reservation, boolean created) { }

    public ReservationWorkflowService(ReservationValidator validator, ReservationPersistenceService persistence,
            ReservationMapper reservations, ReservationResponseFactory responses) {
        this.validator = validator;
        this.persistence = persistence;
        this.reservations = reservations;
        this.responses = responses;
    }

    /** 再確認時は旧トークンと完了状態を置き換える。 */
    public DraftResponse confirm(HttpSession session, ReservationInput input) {
        synchronized (WebUtils.getSessionMutex(session)) {
            ReservationInput valid = validator.validateInput(input);
            DraftResponse draft = new DraftResponse(UUID.randomUUID().toString(), valid.workshopId(), valid.date(),
                    valid.time(), valid.people(), valid.name(), valid.email());
            session.setAttribute(DRAFT, draft);
            session.removeAttribute(COMPLETED);
            return draft;
        }
    }

    public DraftResponse draft(HttpSession session) {
        if (session == null) throw missingDraft();
        synchronized (WebUtils.getSessionMutex(session)) {
            DraftResponse draft = (DraftResponse) session.getAttribute(DRAFT);
            if (draft == null) throw missingDraft();
            return draft;
        }
    }

    /** 完了後の再送は日付の再検証をせず、同じ登録結果を返す。 */
    public Registration register(HttpSession session, String token) {
        UUID requested = validator.validateDraftToken(token);
        if (session == null) throw invalidToken();
        synchronized (WebUtils.getSessionMutex(session)) {
            Completion completion = (Completion) session.getAttribute(COMPLETED);
            if (completion != null) {
                if (!requested.equals(UUID.fromString(completion.token()))) throw invalidToken();
                Reservation saved = reservations.findByDraftToken(completion.token());
                if (saved == null || !saved.getId().equals(completion.reservationId())) throw invalidToken();
                return new Registration(responses.from(saved), false);
            }
            DraftResponse draft = (DraftResponse) session.getAttribute(DRAFT);
            if (draft == null || !requested.equals(UUID.fromString(draft.draftToken()))) throw invalidToken();

            // コミット直後に応答できなかった場合の再送を、初回INSERTと区別する。
            Reservation saved = reservations.findByDraftToken(draft.draftToken());
            boolean created = false;
            if (saved == null) {
                try {
                    saved = persistence.create(draft); // この呼び出しが戻る時点でコミット済み。
                    created = true;
                } catch (DuplicateKeyException ex) {
                    saved = reservations.findByDraftToken(draft.draftToken());
                    if (saved == null) throw ex;
                }
            }
            session.setAttribute(COMPLETED, new Completion(draft.draftToken(), saved.getId()));
            session.removeAttribute(DRAFT);
            return new Registration(responses.from(saved), created);
        }
    }

    public ReservationResponse completed(HttpSession session) {
        if (session == null) throw missingCompleted();
        synchronized (WebUtils.getSessionMutex(session)) {
            Completion completion = (Completion) session.getAttribute(COMPLETED);
            if (completion == null) throw missingCompleted();
            Reservation saved = reservations.findByDraftToken(completion.token());
            if (saved == null || !saved.getId().equals(completion.reservationId())) throw missingCompleted();
            return responses.from(saved);
        }
    }

    /** 予約状態だけを消し、同じセッションの管理者認証は維持する。 */
    public void clear(HttpSession session) {
        if (session == null) return;
        synchronized (WebUtils.getSessionMutex(session)) {
            session.removeAttribute(DRAFT);
            session.removeAttribute(COMPLETED);
        }
    }

    private static ConflictException invalidToken() { return new ConflictException("予約内容を再確認してください。"); }
    private static ResourceNotFoundException missingDraft() { return new ResourceNotFoundException("予約の下書きがありません。"); }
    private static ResourceNotFoundException missingCompleted() { return new ResourceNotFoundException("完了情報がありません。"); }
}
