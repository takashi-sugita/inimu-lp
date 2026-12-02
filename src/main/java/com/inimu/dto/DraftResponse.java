package com.inimu.dto;

/** 同一セッションの確認済み入力。 */
public record DraftResponse(String draftToken, Long workshopId, String date, String time,
        Integer people, String name, String email) implements java.io.Serializable { }
