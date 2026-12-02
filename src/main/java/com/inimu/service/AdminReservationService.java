package com.inimu.service;

import com.inimu.dto.ReservationResponse;
import com.inimu.dto.ReservationUpdateRequest;
import com.inimu.entity.Reservation;
import com.inimu.exception.ConflictException;
import com.inimu.exception.ResourceNotFoundException;
import com.inimu.mapper.ReservationMapper;
import com.inimu.validation.ReservationValidator;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 管理者の予約検索と楽観ロック付き変更を担当する。 */
@Service
public class AdminReservationService {
    private final ReservationMapper reservations;
    private final ReservationValidator validator;
    private final ReservationResponseFactory responses;

    public AdminReservationService(ReservationMapper reservations, ReservationValidator validator, ReservationResponseFactory responses) {
        this.reservations = reservations;
        this.validator = validator;
        this.responses = responses;
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> search(Long id, String date, String sort, String direction) {
        validator.validateSearch(id, date, sort, direction);
        LocalDate parsedDate = date == null ? null : validator.parseDate(date);
        String sortValue = sort == null ? "createdAt" : sort;
        String directionValue = direction == null ? "desc" : direction;
        return reservations.search(id, parsedDate, sortValue, directionValue).stream().map(responses::from).toList();
    }

    @Transactional(readOnly = true)
    public ReservationResponse find(long id) {
        Reservation item = reservations.findById(id);
        if (item == null) throw notFound();
        return responses.from(item);
    }

    @Transactional
    public ReservationResponse update(long id, ReservationUpdateRequest request) {
        ReservationUpdateRequest valid = validator.validateUpdate(request);
        Reservation item = new Reservation();
        item.setId(id);
        item.setDate(validator.parseDate(valid.date()));
        item.setTime(validator.parseTime(valid.time()));
        item.setPeople(valid.people());
        item.setName(valid.name());
        item.setEmail(valid.email());
        item.setVersion(valid.version());
        if (reservations.update(item) == 0) failIfMissingOrConflicted(id);
        Reservation updated = reservations.findById(id);
        if (updated == null) throw new IllegalStateException("更新結果を取得できませんでした。");
        return responses.from(updated);
    }

    @Transactional
    public void delete(long id, int version) {
        if (reservations.delete(id, version) == 0) failIfMissingOrConflicted(id);
    }

    /** MySQLの現在読み取りで存在を確認し、古いスナップショットによる誤判定を防ぐ。 */
    private void failIfMissingOrConflicted(long id) {
        if (reservations.findByIdForUpdate(id) == null) throw notFound();
        throw new ConflictException("予約が更新されています。最新情報を取得してください。");
    }

    private static ResourceNotFoundException notFound() { return new ResourceNotFoundException("予約が見つかりません。"); }
}
