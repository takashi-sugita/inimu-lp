package com.inimu.dto;

import jakarta.validation.constraints.*;

/** 確認時に受け取る入力。氏名は検証前に整形する。 */
public record ReservationInput(
        @NotNull(message = "体験を選択してください。") @Positive(message = "体験を選択してください。") Long workshopId,
        @NotBlank(message = "希望日を入力してください。") String date,
        @NotBlank(message = "希望時間を入力してください。") String time,
        @NotNull(message = "人数を入力してください。") @Min(value = 1, message = "人数は1～10名で入力してください。") @Max(value = 10, message = "人数は1～10名で入力してください。") Integer people,
        @NotBlank(message = "氏名を入力してください。") @Size(max = 80, message = "氏名は80文字以内で入力してください。") String name,
        @NotBlank(message = "メールアドレスを入力してください。") @Size(max = 254, message = "メールアドレスは254文字以内で入力してください。")
        @Email(message = "メールアドレスの形式を確認してください。")
        @Pattern(regexp = "^[^@\\s]+@example\\.com$", flags = Pattern.Flag.CASE_INSENSITIVE, message = "example.comのメールアドレスを入力してください。") String email) { }
