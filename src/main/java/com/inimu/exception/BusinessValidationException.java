package com.inimu.exception;

import java.util.Map;

/** 入力項目ごとの検証結果を画面へ返す。 */
public class BusinessValidationException extends RuntimeException {
    private final Map<String, String> fieldErrors;

    public BusinessValidationException(Map<String, String> fieldErrors) {
        super("入力内容を確認してください。");
        this.fieldErrors = Map.copyOf(fieldErrors);
    }

    public Map<String, String> getFieldErrors() { return fieldErrors; }
}
