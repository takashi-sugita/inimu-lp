package com.inimu.dto;

/** 予約登録には確認時のトークンのみを受け取る。 */
public record ReservationCreateRequest(String draftToken) { }
