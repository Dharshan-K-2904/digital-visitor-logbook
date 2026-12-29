package com.visitorlogbook.service;

import com.visitorlogbook.dao.VisitRequestDAO;
import com.visitorlogbook.dao.UserDAO;
import com.visitorlogbook.model.VisitRequest;
import com.visitorlogbook.model.User;
import com.visitorlogbook.model.UserRole;
import com.visitorlogbook.model.VisitStatus;
import com.visitorlogbook.observer.NotificationObserver;
import com.visitorlogbook.observer.VisitRequestSubject;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * VisitRequestServiceImpl – Service-layer implementation.
 *
 * Acts as the single orchestration point for all visit-request business
 * logic: it calls the DAO for persistence and fires Observer events for
 * cross-cutting notification concerns.
 *
 * Controllers are wired to the {@link VisitRequestService} interface (DIP),
 * not to this concrete class.
 *
 * Design Patterns applied:
 *  - DAO Pattern    : delegates all DB access to {@link VisitRequestDAO}.
 *  - Observer       : fires domain events via {@link VisitRequestSubject}.
 *
 * Design Principles:
 *  - Single Responsibility : owns visit-request business logic only.
 *  - Separation of Concerns: persistence = DAO; notifications = Observer.
 *  - Dependency Inversion  : depends on the DAO interface, not its impl.
 */
@Service
public class VisitRequestServiceImpl implements VisitRequestService {

    private final VisitRequestDAO       visitDAO;
    private final UserDAO userDAO;
    private final VisitRequestSubject   subject;

    /**
     * Constructor injection – both collaborators are injected as abstractions.
     * The Spring container resolves the concrete implementation at runtime.
     */
    public VisitRequestServiceImpl(VisitRequestDAO visitDAO,
                                   UserDAO userDAO,
                                   VisitRequestSubject subject,
                                   NotificationObserver notificationObserver) {
        this.visitDAO = visitDAO;
        this.userDAO = userDAO;
        this.subject  = subject;
        // Register the default notification observer at startup.
        this.subject.attach(notificationObserver);
    }

    // ── Business operations ───────────────────────────────────────────────────

    @Override
    @Transactional
    public VisitRequest submit(VisitRequest req) {
        if (req == null || req.getVisitorId() == null || req.getHostId() == null) {
            throw new IllegalArgumentException("Visitor and host are required.");
        }
        if (req.getPurpose() == null || req.getPurpose().isBlank() || req.getPurpose().trim().length() > 255) {
            throw new IllegalArgumentException("Purpose is required and must be at most 255 characters.");
        }
        if (req.getVisitDate() == null || req.getVisitDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Visit date must be today or a future date.");
        }
        User visitor = userDAO.findById(req.getVisitorId());
        User host = userDAO.findById(req.getHostId());
        if (visitor == null || !visitor.isActive()
                || UserRole.fromString(visitor.getRole()) != UserRole.VISITOR) {
            throw new IllegalArgumentException("An active visitor account is required.");
        }
        if (host == null || !host.isActive() || UserRole.fromString(host.getRole()) != UserRole.HOST) {
            throw new IllegalArgumentException("Select an active host account.");
        }
        req.setVisitorName(visitor.getName());
        req.setHostName(host.getName());
        req.setPurpose(req.getPurpose().trim());
        req.setStatus(VisitStatus.PENDING.name());
        VisitRequest saved = visitDAO.save(req);
        subject.notifyObservers(NotificationObserver.REQUEST_SUBMITTED);
        return saved;
    }

    @Override
    public boolean approve(Long id, Long hostId) {
        boolean updated = visitDAO.updateStatus(id, hostId, VisitStatus.PENDING.name(),
                VisitStatus.APPROVED.name(), null);
        if (!updated) return false;
        subject.notifyObservers(NotificationObserver.REQUEST_APPROVED);
        return true;
    }

    @Override
    public boolean reject(Long id, Long hostId, String reason) {
        if (reason != null && reason.trim().length() > 255) {
            throw new IllegalArgumentException("Rejection reason must be at most 255 characters.");
        }
        boolean updated = visitDAO.updateStatus(id, hostId, VisitStatus.PENDING.name(),
                VisitStatus.REJECTED.name(), reason == null || reason.isBlank() ? null : reason.trim());
        if (!updated) return false;
        subject.notifyObservers(NotificationObserver.REQUEST_REJECTED);
        return true;
    }

    @Override
    public boolean checkIn(Long id, Long actorId, UserRole actorRole) {
        VisitRequest r = visitDAO.findById(id);
        if (r == null || !VisitStatus.APPROVED.name().equals(r.getStatus())
                || (actorRole != UserRole.SECURITY
                    && (actorRole != UserRole.VISITOR || actorId == null || !actorId.equals(r.getVisitorId())))) {
            return false;
        }
        if (!visitDAO.updateCheckIn(id, actorRole == UserRole.VISITOR ? actorId : null)) {
            return false;
        }
        subject.notifyObservers(NotificationObserver.CHECKED_IN);
        return true;
    }

    @Override
    public boolean checkOut(Long id, Long actorId, UserRole actorRole) {
        VisitRequest r = visitDAO.findById(id);
        if (r == null || !VisitStatus.CHECKED_IN.name().equals(r.getStatus())
                || (actorRole != UserRole.SECURITY
                    && (actorRole != UserRole.VISITOR || actorId == null || !actorId.equals(r.getVisitorId())))) {
            return false;
        }
        if (!visitDAO.updateCheckOut(id, actorRole == UserRole.VISITOR ? actorId : null)) {
            return false;
        }
        subject.notifyObservers(NotificationObserver.CHECKED_OUT);
        return true;
    }

    // ── Read-only delegations ─────────────────────────────────────────────────

    @Override public VisitRequest findById(Long id)                         { return visitDAO.findById(id); }
    @Override public List<VisitRequest> findAll()                           { return visitDAO.findAll(); }
    @Override public List<VisitRequest> findByVisitorId(Long visitorId)     { return visitDAO.findByVisitorId(visitorId); }
    @Override public List<VisitRequest> findByVisitorId(Long visitorId, int limit) {
        validateLimit(limit);
        return visitDAO.findByVisitorId(visitorId, limit);
    }
    @Override public List<VisitRequest> findByHostId(Long hostId)           { return visitDAO.findByHostId(hostId); }
    @Override public List<VisitRequest> findByHostId(Long hostId, int limit) {
        validateLimit(limit);
        return visitDAO.findByHostId(hostId, limit);
    }
    @Override public List<VisitRequest> findByStatus(String status)         { return visitDAO.findByStatus(status); }
    @Override public List<VisitRequest> findFiltered(LocalDate from, LocalDate to, String status) {
        validateFilters(from, to, status);
        return visitDAO.findFiltered(from, to, normalizeStatus(status));
    }
    @Override public List<VisitRequest> findFiltered(LocalDate from, LocalDate to, String status, int limit) {
        validateLimit(limit);
        validateFilters(from, to, status);
        return visitDAO.findFiltered(from, to, normalizeStatus(status), limit);
    }

    private void validateFilters(LocalDate from, LocalDate to, String status) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("Start date must not be after end date.");
        }
        if (status != null && !status.isBlank()) {
            try {
                VisitStatus.valueOf(status.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Unsupported visit status.", ex);
            }
        }
    }

    private static String normalizeStatus(String status) {
        return status == null || status.isBlank() ? null : status.trim().toUpperCase(java.util.Locale.ROOT);
    }

    private static void validateLimit(int limit) {
        if (limit < 1 || limit > 100) {
            throw new IllegalArgumentException("Result limit must be between 1 and 100.");
        }
    }
    @Override public List<VisitRequest> findRecent(int limit) {
        if (limit < 1 || limit > 100) throw new IllegalArgumentException("Result limit must be between 1 and 100.");
        return visitDAO.findRecent(limit);
    }
    @Override public long countByStatus(String status)                      { return visitDAO.countByStatus(status); }
    @Override public long countByDate(LocalDate date)                       { return visitDAO.countByDate(date); }
}
