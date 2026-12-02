package com.inimu.service;

import com.inimu.dto.DraftResponse;
import com.inimu.dto.ReservationInput;
import com.inimu.entity.Reservation;
import com.inimu.exception.BusinessValidationException;
import com.inimu.exception.ConflictException;
import com.inimu.mapper.ReservationMapper;
import com.inimu.mapper.WorkshopMapper;
import com.inimu.validation.ReservationValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 新規登録を独立トランザクションでコミットし、成功後だけ呼び出し元へ返す。 */
@Service
public class ReservationPersistenceService {
    private final ReservationMapper reservations;
    private final WorkshopMapper workshops;
    private final ReservationValidator validator;

    public ReservationPersistenceService(ReservationMapper reservations, WorkshopMapper workshops, ReservationValidator validator) {
        this.reservations = reservations;
        this.workshops = workshops;
        this.validator = validator;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Reservation create(DraftResponse draft) {
        ReservationInput input = new ReservationInput(draft.workshopId(), draft.date(), draft.time(), draft.people(), draft.name(), draft.email());
        try { validator.validateInput(input); }
        catch (BusinessValidationException ex) { throw new ConflictException("予約内容を再確認してください。"); }
        if (workshops.findActiveForUpdate(input.workshopId()) == null)
            throw new ConflictException("体験情報が変更されました。予約内容を再確認してください。");
        Reservation reservation = new Reservation();
        reservation.setWorkshopId(input.workshopId());
        reservation.setDate(validator.parseDate(input.date()));
        reservation.setTime(validator.parseTime(input.time()));
        reservation.setPeople(input.people());
        reservation.setName(input.name());
        reservation.setEmail(input.email());
        reservation.setDraftToken(draft.draftToken());
        reservations.insert(reservation);
        Reservation saved = reservations.findById(reservation.getId());
        if (saved == null) throw new IllegalStateException("登録結果を取得できませんでした。");
        return saved;
    }
}
