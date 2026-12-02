package com.inimu.controller;

import com.inimu.dto.ReservationResponse;
import com.inimu.dto.ReservationUpdateRequest;
import com.inimu.service.AdminReservationService;
import com.inimu.validation.AdminReservationParameters;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** 管理者だけが利用できる予約検索・詳細・更新・削除API。 */
@RestController
@RequestMapping("/api/admin/reservations")
public class AdminReservationController {
    private final AdminReservationService reservations;
    private final AdminReservationParameters parameters;

    public AdminReservationController(AdminReservationService reservations, AdminReservationParameters parameters) {
        this.reservations = reservations;
        this.parameters = parameters;
    }

    @GetMapping
    public ResponseEntity<List<ReservationResponse>> search(@RequestParam(required = false) String id,
            @RequestParam(required = false) String date, @RequestParam(required = false) String sort,
            @RequestParam(required = false) String direction) {
        Long parsedId = id == null ? null : parameters.requiredId(id);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(reservations.search(parsedId, date, sort, direction));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ReservationResponse> find(@PathVariable String id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(reservations.find(parameters.requiredId(id)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ReservationResponse> update(@PathVariable String id, @RequestBody ReservationUpdateRequest input) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(reservations.update(parameters.requiredId(id), input));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id, @RequestParam(required = false) String version) {
        reservations.delete(parameters.requiredId(id), parameters.requiredVersion(version));
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}
