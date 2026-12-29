package com.visitorlogbook.api;

import com.visitorlogbook.model.UserRole;
import com.visitorlogbook.service.VisitRequestService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/security/requests")
public class SecurityRequestsApiController {

    private final VisitRequestService visitService;

    public SecurityRequestsApiController(VisitRequestService visitService) {
        this.visitService = visitService;
    }

    @GetMapping
    public List<VisitRequestResponse> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "50") int limit) {
        return visitService.findFiltered(from, to, status, limit).stream()
                .map(VisitRequestResponse::from)
                .toList();
    }

    @PostMapping("/{id}/check-in")
    public VisitRequestResponse checkIn(@PathVariable Long id) {
        if (!visitService.checkIn(id, null, UserRole.SECURITY)) {
            throw new ApiConflictException("Request is not approved for check-in.");
        }
        return VisitRequestResponse.from(visitService.findById(id));
    }

    @PostMapping("/{id}/check-out")
    public VisitRequestResponse checkOut(@PathVariable Long id) {
        if (!visitService.checkOut(id, null, UserRole.SECURITY)) {
            throw new ApiConflictException("Request is not checked in.");
        }
        return VisitRequestResponse.from(visitService.findById(id));
    }
}
