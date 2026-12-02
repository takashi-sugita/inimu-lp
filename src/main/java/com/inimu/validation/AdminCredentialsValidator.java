package com.inimu.validation;

import com.inimu.exception.BusinessValidationException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/** BCryptの入力上限は文字数ではなくUTF-8のバイト数で確認する。 */
@Component
public class AdminCredentialsValidator {
    public void validate(String username, String password) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (username == null || username.isBlank() || username.length() > 64)
            errors.put("username", "ログインIDは1～64文字で入力してください。");
        if (password == null || password.isEmpty() || password.getBytes(StandardCharsets.UTF_8).length > 72)
            errors.put("password", "パスワードは1～72 UTF-8バイトで入力してください。");
        if (!errors.isEmpty()) throw new BusinessValidationException(errors);
    }
}
