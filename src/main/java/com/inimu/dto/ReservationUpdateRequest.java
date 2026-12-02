package com.inimu.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** 管理者が変更できる項目と競合検出用の版。 */
public record ReservationUpdateRequest(String date, String time, Integer people, String name,
        String email, @NotNull(message = "versionを指定してください。") @Min(value = 0, message = "versionは0以上で指定してください。") Integer version) { }
