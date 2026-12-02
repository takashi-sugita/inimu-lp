package com.inimu.controller;

import com.inimu.dto.WorkshopResponse;
import com.inimu.service.WorkshopService;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 一般利用者に有効な体験情報を提供する。 */
@RestController
public class WorkshopController {
    private final WorkshopService workshops;

    public WorkshopController(WorkshopService workshops) { this.workshops = workshops; }

    @GetMapping("/api/workshops")
    public ResponseEntity<List<WorkshopResponse>> findActive() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(workshops.findActive());
    }
}
