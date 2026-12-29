package com.visitorlogbook.api;

import com.visitorlogbook.model.User;
import com.visitorlogbook.model.UserRole;
import com.visitorlogbook.model.VisitRequest;
import com.visitorlogbook.service.UserManagementService;
import com.visitorlogbook.service.VisitRequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/visitor/requests")
public class VisitorRequestsApiController {

    private final VisitRequestService visitService;
    private final UserManagementService userService;

    public VisitorRequestsApiController(
            VisitRequestService visitService, UserManagementService userService) {
        this.visitService = visitService;
        this.userService = userService;
    }

    @GetMapping
    public List<VisitRequestResponse> list(
            Authentication authentication,
            @RequestParam(defaultValue = "50") int limit) {
        User visitor = currentUser(authentication);
        return visitService.findByVisitorId(visitor.getId(), limit).stream()
                .map(VisitRequestResponse::from)
                .toList();
    }

    @PostMapping
    public ResponseEntity<VisitRequestResponse> submit(
            @Valid @RequestBody VisitRequestCreateRequest input,
            Authentication authentication) {
        User visitor = currentUser(authentication);
        VisitRequest request = new VisitRequest();
        request.setVisitorId(visitor.getId());
        request.setHostId(input.hostId());
        request.setPurpose(input.purpose());
        request.setVisitDate(input.visitDate());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(VisitRequestResponse.from(visitService.submit(request)));
    }

    @PostMapping("/{id}/check-in")
    public VisitRequestResponse checkIn(@PathVariable Long id, Authentication authentication) {
        User visitor = currentUser(authentication);
        if (!visitService.checkIn(id, visitor.getId(), UserRole.VISITOR)) {
            throw new ApiConflictException("The request is not owned by you or is not approved for check-in.");
        }
        return VisitRequestResponse.from(visitService.findById(id));
    }

    @PostMapping("/{id}/check-out")
    public VisitRequestResponse checkOut(@PathVariable Long id, Authentication authentication) {
        User visitor = currentUser(authentication);
        if (!visitService.checkOut(id, visitor.getId(), UserRole.VISITOR)) {
            throw new ApiConflictException("The request is not owned by you or is not checked in.");
        }
        return VisitRequestResponse.from(visitService.findById(id));
    }

    private User currentUser(Authentication authentication) {
        User user = userService.findByEmail(authentication.getName());
        if (user == null || !user.isActive()) {
            throw new ApiNotFoundException("Authenticated account is no longer available.");
        }
        return user;
    }
}
