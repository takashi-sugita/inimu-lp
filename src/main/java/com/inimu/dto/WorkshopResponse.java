package com.inimu.dto;

/** 公開可能な体験情報。 */
public record WorkshopResponse(Long id, String name, Integer price, Integer durationMinutes,
        Integer fragranceChoices, Integer selectedFragrances, String takeHome, String location) { }
