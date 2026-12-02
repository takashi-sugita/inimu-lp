package com.inimu.dto;

import java.util.Map;

/** 画面に返す共通エラー。 */
public record ErrorResponse(String code, String message, Map<String, String> fieldErrors) { }
