package com.inimu.exception;

/** 確認状態の不一致や更新競合を表す。 */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) { super(message); }
}
