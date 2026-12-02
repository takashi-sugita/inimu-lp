package com.inimu.dto;

/** CSRFトークンと送信先ヘッダー名。 */
public record CsrfResponse(String token, String headerName) { }
