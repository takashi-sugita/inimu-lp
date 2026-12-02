package com.inimu.service;

import com.inimu.dto.ReservationResponse;
import com.inimu.entity.Reservation;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/** DBの日時を公開APIで定めたJSTと時分形式に整える。 */
@Component
public class ReservationResponseFactory {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final ZoneOffset JST = ZoneOffset.ofHours(9);

    public ReservationResponse from(Reservation item) {
        return new ReservationResponse(item.getId(), item.getWorkshopId(), item.getWorkshopName(),
                item.getDate().toString(), item.getTime().format(TIME), item.getPeople(), item.getName(), item.getEmail(),
                item.getCreatedAt().atOffset(JST).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                item.getUpdatedAt().atOffset(JST).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME), item.getVersion());
    }
}
