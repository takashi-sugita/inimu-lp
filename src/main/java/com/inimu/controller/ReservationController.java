package com.inimu.controller;

import com.inimu.dto.DraftResponse;
import com.inimu.dto.ReservationCreateRequest;
import com.inimu.dto.ReservationInput;
import com.inimu.dto.ReservationResponse;
import com.inimu.service.ReservationWorkflowService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** 一般利用者のセッションに限定した予約操作。 */
@RestController
public class ReservationController {
    private final ReservationWorkflowService reservations;

    public ReservationController(ReservationWorkflowService reservations) { this.reservations = reservations; }

    @PostMapping("/api/reservations/confirm")
    public ResponseEntity<DraftResponse> confirm(@RequestBody ReservationInput input, HttpServletRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(reservations.confirm(request.getSession(true), input));
    }

    @GetMapping("/api/reservations/draft")
    public ResponseEntity<DraftResponse> draft(HttpServletRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(reservations.draft(request.getSession(false)));
    }

    @DeleteMapping("/api/reservations/draft")
    public ResponseEntity<Void> clear(HttpServletRequest request) {
        reservations.clear(request.getSession(false));
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @PostMapping("/api/reservations")
    public ResponseEntity<ReservationResponse> register(@RequestBody ReservationCreateRequest input, HttpServletRequest request) {
        ReservationWorkflowService.Registration result = reservations.register(request.getSession(false), input == null ? null : input.draftToken());
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .cacheControl(CacheControl.noStore()).body(result.reservation());
    }

    @GetMapping("/api/reservations/completed")
    public ResponseEntity<ReservationResponse> completed(HttpServletRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(reservations.completed(request.getSession(false)));
    }
}
