package com.inimu.exception;

/** 対象が存在しない場合。 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) { super(message); }
}
