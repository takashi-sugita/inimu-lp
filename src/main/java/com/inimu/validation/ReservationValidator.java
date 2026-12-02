package com.inimu.validation;

import com.inimu.dto.ReservationInput;
import com.inimu.dto.ReservationUpdateRequest;
import com.inimu.exception.BusinessValidationException;
import com.inimu.mapper.WorkshopMapper;
import jakarta.validation.Validator;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** サンプル生成条件とは独立した通常予約・管理操作の検証。 */
@Component
public class ReservationValidator {
    private static final ZoneId JST = ZoneId.of("Asia/Tokyo");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT);
    private final Validator beanValidator;
    private final WorkshopMapper workshops;
    private final Clock clock;

    public ReservationValidator(Validator beanValidator, WorkshopMapper workshops, Clock clock) {
        this.beanValidator = beanValidator;
        this.workshops = workshops;
        this.clock = clock;
    }

    /** 有効プランを確認し、前後空白を除去した氏名を返す。 */
    public ReservationInput validateInput(ReservationInput input) {
        if (input == null) throw invalid("body", "入力内容を指定してください。");
        ReservationInput normalized = normalize(input);
        Map<String, String> errors = checkReservation(normalized);
        if (!errors.containsKey("workshopId") && workshops.findById(normalized.workshopId()) == null) {
            errors.put("workshopId", "有効な体験を選択してください。");
        }
        throwIfInvalid(errors);
        return normalized;
    }

    /** 編集では体験IDを変更せず、予約入力と同じ項目規則を適用する。 */
    public ReservationUpdateRequest validateUpdate(ReservationUpdateRequest input) {
        if (input == null) throw invalid("body", "入力内容を指定してください。");
        ReservationInput normalized = normalize(new ReservationInput(1L, input.date(), input.time(), input.people(), input.name(), input.email()));
        Map<String, String> errors = checkReservation(normalized);
        beanValidator.validate(input).forEach(v -> errors.putIfAbsent(v.getPropertyPath().toString(), v.getMessage()));
        throwIfInvalid(errors);
        return new ReservationUpdateRequest(normalized.date(), normalized.time(), normalized.people(), normalized.name(), normalized.email(), input.version());
    }

    private ReservationInput normalize(ReservationInput input) {
        return new ReservationInput(input.workshopId(), input.date(), input.time(), input.people(),
                input.name() == null ? null : input.name().trim(), input.email());
    }

    private Map<String, String> checkReservation(ReservationInput input) {
        Map<String, String> errors = new LinkedHashMap<>();
        beanValidator.validate(input).forEach(v -> errors.putIfAbsent(v.getPropertyPath().toString(), v.getMessage()));
        if (input.date() != null && !input.date().isBlank()) {
            try {
                LocalDate date = parseDate(input.date());
                if (date.isBefore(LocalDate.now(clock.withZone(JST)).plusDays(1))) errors.put("date", "希望日は翌日以降を選択してください。");
            } catch (DateTimeParseException e) { errors.put("date", "希望日はyyyy-MM-dd形式で入力してください。"); }
        }
        if (input.time() != null && !input.time().isBlank()) {
            try { parseTime(input.time()); }
            catch (DateTimeParseException e) { errors.put("time", "希望時間はHH:mm形式で入力してください。"); }
        }
        return errors;
    }

    public LocalDate parseDate(String value) {
        if (value == null || !value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) throw new DateTimeParseException("invalid date", value == null ? "" : value, 0);
        LocalDate result = LocalDate.parse(value, DATE);
        if (result.getYear() < 1) throw new DateTimeParseException("invalid year", value, 0);
        return result;
    }

    public LocalTime parseTime(String value) {
        if (value == null || !value.matches("[0-9]{2}:[0-9]{2}")) throw new DateTimeParseException("invalid time", value == null ? "" : value, 0);
        return LocalTime.parse(value, TIME);
    }

    /** 検索日には翌日以降の制約を付けない。 */
    public void validateSearch(Long id, String date, String sort, String direction) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (id != null && id <= 0) errors.put("id", "IDは正の整数で指定してください。");
        if (date != null) try { parseDate(date); } catch (DateTimeParseException e) { errors.put("date", "日付はyyyy-MM-dd形式で指定してください。"); }
        if (sort != null && !sort.equals("createdAt") && !sort.equals("date")) errors.put("sort", "ソート条件を確認してください。");
        if (direction != null && !direction.equals("asc") && !direction.equals("desc")) errors.put("direction", "ソート順を確認してください。");
        throwIfInvalid(errors);
    }

    public void validateIdAndVersion(Long id, Integer version) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (id == null || id <= 0) errors.put("id", "IDは正の整数で指定してください。");
        if (version == null || version < 0) errors.put("version", "versionは0以上の整数で指定してください。");
        throwIfInvalid(errors);
    }

    public UUID validateDraftToken(String token) {
        if (token == null || !token.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))
            throw invalid("draftToken", "トークンの形式を確認してください。");
        return UUID.fromString(token);
    }

    private static BusinessValidationException invalid(String field, String message) {
        return new BusinessValidationException(Map.of(field, message));
    }
    private static void throwIfInvalid(Map<String, String> errors) {
        if (!errors.isEmpty()) throw new BusinessValidationException(errors);
    }
}
