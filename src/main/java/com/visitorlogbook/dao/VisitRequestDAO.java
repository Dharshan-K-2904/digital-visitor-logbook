package com.visitorlogbook.dao;

import com.visitorlogbook.model.VisitRequest;
import java.time.LocalDate;
import java.util.List;

public interface VisitRequestDAO {
    List<VisitRequest> findAll();
    VisitRequest findById(Long id);
    List<VisitRequest> findByVisitorId(Long visitorId);
    List<VisitRequest> findByVisitorId(Long visitorId, int limit);
    List<VisitRequest> findByHostId(Long hostId);
    List<VisitRequest> findByHostId(Long hostId, int limit);
    List<VisitRequest> findByStatus(String status);
    List<VisitRequest> findFiltered(LocalDate from, LocalDate to, String status);
    List<VisitRequest> findFiltered(LocalDate from, LocalDate to, String status, int limit);
    List<VisitRequest> findRecent(int limit);
    VisitRequest save(VisitRequest req);
    boolean updateStatus(Long id, Long hostId, String expectedStatus, String status, String rejectionReason);
    boolean updateCheckIn(Long id, Long visitorId);
    boolean updateCheckOut(Long id, Long visitorId);
    long countByStatus(String status);
    long countByDate(LocalDate date);
}
