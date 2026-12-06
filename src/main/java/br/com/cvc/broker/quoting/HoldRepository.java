package br.com.cvc.broker.quoting;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import io.quarkus.hibernate.orm.panache.PanacheRepository;

@ApplicationScoped
public class HoldRepository implements PanacheRepository<Hold> {

    public List<Hold> findActiveByClient(final UUID apiClientId) {
        return find("apiClientId = ?1 and status = ?2", apiClientId, Hold.Status.ACTIVE)
                        .list();
    }

    public Hold findActiveByHoldId(final UUID holdId) {
        return find("holdId = ?1 and status = ?2", holdId, Hold.Status.ACTIVE)
                        .firstResult();
    }

    public List<Hold> findExpired() {
        return find("status = ?1 and expiresAt < ?2", Hold.Status.ACTIVE, Instant.now())
                        .list();
    }

    public long countActiveByNight(final long roomTypeId, final java.time.LocalDate stayDate) {
        return count("roomTypeId = ?1 and stayDate = ?2 and status = ?3",
                        roomTypeId, stayDate, Hold.Status.ACTIVE);
    }
}
