package com.visitorlogbook.observer;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * VisitRequestSubject – Observer Pattern: Concrete Subject.
 *
 * Holds the list of registered {@link Observer}s and fires events
 * whenever a visit-request status changes (approved, rejected, checked-in,
 * checked-out). Controllers / services call {@link #notifyObservers(String)}
 * after every state transition.
 *
 * Design Patterns:
 * - Observer : concrete Subject that manages and notifies its Observer list.
 *
 * Design Principles:
 * - Single Responsibility : only manages observers and event dispatch.
 * - Open/Closed : add new Observers without touching this class.
 * - Dependency Inversion : depends on {@link Observer} abstraction, not
 * concrete implementations.
 */
@Component
public class VisitRequestSubject implements Subject {

    private static final Logger log = LoggerFactory.getLogger(VisitRequestSubject.class);

    /** Thread-safe observer list. */
    private final CopyOnWriteArrayList<Observer> observers = new CopyOnWriteArrayList<>();

    // ── Subject contract ──────────────────────────────────────────────────────

    @Override
    public void attach(Observer observer) {
        if (observer != null) observers.addIfAbsent(observer);
    }

    @Override
    public void detach(Observer observer) {
        observers.remove(observer);
    }

    /**
     * Broadcast {@code event} to every registered observer.
     * Observers are notified in registration order.
     *
     * @param event a domain event string such as
     *              {@code "REQUEST_APPROVED"}, {@code "REQUEST_REJECTED"},
     *              {@code "CHECKED_IN"}, or {@code "CHECKED_OUT"}.
     */
    @Override
    public void notifyObservers(String event) {
        for (Observer observer : observers) {
            try {
                observer.update(event);
            } catch (Exception ex) {
                log.error("Observer failed while handling visit-request event '{}'.", event, ex);
            }
        }
    }

    /**
     * Returns an unmodifiable view of the current observer list (for diagnostics).
     */
    public List<Observer> getObservers() {
        return List.copyOf(observers);
    }
}
