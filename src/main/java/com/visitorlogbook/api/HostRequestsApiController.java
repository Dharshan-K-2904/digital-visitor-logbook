package com.visitorlogbook.api;

import com.visitorlogbook.model.User;
import com.visitorlogbook.service.UserManagementService;
import com.visitorlogbook.service.VisitRequestService;
import jakarta.validation.Valid;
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
@RequestMapping("/api/v1/host/requests")
public class HostRequestsApiController {

    private final VisitRequestService visitService;
    private final UserManagementService userService;

    public HostRequestsApiController(
            VisitRequestService visitService, UserManagementService userService) {
        this.visitService = visitService;
        this.userService = userService;
    }

    @GetMapping
    public List<VisitRequestResponse> list(
            Authentication authentication,
            @RequestParam(defaultValue = "50") int limit) {
        User host = currentUser(authentication);
        return visitService.findByHostId(host.getId(), limit).stream()
                .map(VisitRequestResponse::from)
                .toList();
    }

    @PostMapping("/{id}/approve")
    public VisitRequestResponse approve(@PathVariable Long id, Authentication authentication) {
        User host = currentUser(authentication);
        if (!visitService.approve(id, host.getId())) {
            throw new ApiConflictException("Request was not found, is not assigned to you, or is no longer pending.");
        }
        return VisitRequestResponse.from(visitService.findById(id));
    }

    @PostMapping("/{id}/reject")
    public VisitRequestResponse reject(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) RejectionRequest input,
            Authentication authentication) {
        User host = currentUser(authentication);
        String reason = input == null ? null : input.reason();
        if (!visitService.reject(id, host.getId(), reason)) {
            throw new ApiConflictException("Request was not found, is not assigned to you, or is no longer pending.");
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
