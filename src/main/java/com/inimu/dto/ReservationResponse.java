package com.inimu.dto;

/** 内部トークンを含めない予約応答。日時は後続層で指定形式に変換する。 */
public record ReservationResponse(Long id, Long workshopId, String workshopName, String date, String time,
        Integer people, String name, String email, String createdAt, String updatedAt, Integer version) { }
