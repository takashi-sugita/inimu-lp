package com.inimu.validation;

import com.inimu.exception.BusinessValidationException;
import java.util.Map;
import org.springframework.stereotype.Component;

/** URLのID・versionは符号や小数を許さず、範囲超過も入力エラーにする。 */
@Component
public class AdminReservationParameters {
    public long requiredId(String value) {
        try {
            if (value == null || !value.matches("[0-9]+")) throw new NumberFormatException();
            long id = Long.parseLong(value);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException ex) {
            throw new BusinessValidationException(Map.of("id", "IDは正の整数で指定してください。"));
        }
    }

    public Integer requiredVersion(String value) {
        try {
            if (value == null || !value.matches("[0-9]+")) throw new NumberFormatException();
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            throw new BusinessValidationException(Map.of("version", "versionは0以上の整数で指定してください。"));
        }
    }
}
