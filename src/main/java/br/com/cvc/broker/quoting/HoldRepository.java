package br.com.cvc.broker.quoting;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import io.quarkus.hibernate.orm.panache.PanacheRepository;

@ApplicationScoped
public class HoldRepository implements PanacheRepository<Hold> {

    /** Holds do cliente no período [checkIn, checkOut), todos os status. */
    public List<Hold> findByClient(final UUID apiClientId, final java.time.LocalDate checkIn,
                    final java.time.LocalDate checkOut) {
        return find("apiClientId = ?1 and stayDate >= ?2 and stayDate < ?3 order by stayDate",
                        apiClientId, checkIn, checkOut).list();
    }

    public List<Hold> findActiveByClient(final UUID apiClientId) {
        return find("apiClientId = ?1 and status = ?2", apiClientId, Hold.Status.ACTIVE)
                        .list();
    }

    /** Holds confirmados do cliente no período (reservas firmes). */
    public List<Hold> findConfirmedByClient(final UUID apiClientId,
                    final java.time.LocalDate checkIn, final java.time.LocalDate checkOut) {
        return find("apiClientId = ?1 and status = ?2 and stayDate >= ?3 and stayDate < ?4 order by holdId, stayDate",
                        apiClientId, Hold.Status.CONFIRMED, checkIn, checkOut).list();
    }

    /** Todas as noites ativas de um hold (o confirm precisa confirmar o hold inteiro). */
    public List<Hold> findActiveByHoldIdList(final UUID holdId) {
        return find("holdId = ?1 and status = ?2", holdId, Hold.Status.ACTIVE).list();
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
