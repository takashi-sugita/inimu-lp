package com.inimu.service;

import com.inimu.dto.WorkshopResponse;
import com.inimu.entity.Workshop;
import com.inimu.mapper.WorkshopMapper;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 有効な体験を公開用の情報に変換する。 */
@Service
public class WorkshopService {
    private final WorkshopMapper workshops;

    public WorkshopService(WorkshopMapper workshops) { this.workshops = workshops; }

    @Transactional(readOnly = true)
    public List<WorkshopResponse> findActive() {
        return workshops.findActive().stream().map(this::toResponse).toList();
    }

    private WorkshopResponse toResponse(Workshop workshop) {
        return new WorkshopResponse(workshop.getId(), workshop.getName(), workshop.getPrice(),
                workshop.getDurationMinutes(), workshop.getFragranceChoices(), workshop.getSelectedFragrances(),
                workshop.getTakeHome(), workshop.getLocation());
    }
}
