package com.visitorlogbook.api;

import com.visitorlogbook.model.VisitRequest;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record VisitRequestResponse(
        Long id,
        Long visitorId,
        String visitorName,
        Long hostId,
        String hostName,
        String purpose,
        LocalDate visitDate,
        String status,
        String rejectionReason,
        LocalDateTime checkIn,
        LocalDateTime checkOut,
        Long durationMinutes,
        LocalDateTime createdAt) {

    public static VisitRequestResponse from(VisitRequest request) {
        return new VisitRequestResponse(
                request.getId(),
                request.getVisitorId(),
                request.getVisitorName(),
                request.getHostId(),
                request.getHostName(),
                request.getPurpose(),
                request.getVisitDate(),
                request.getStatus(),
                request.getRejectionReason(),
                request.getCheckIn(),
                request.getCheckOut(),
                request.getDurationMinutes(),
                request.getCreatedAt());
    }
}
