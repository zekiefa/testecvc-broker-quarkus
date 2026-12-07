package br.com.cvc.broker.quoting;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import io.quarkus.hibernate.orm.panache.PanacheEntityBase;

/**
 * Bloqueio temporario de allotment por noite (hold).
 *
 * <p>Um hold agrupa uma ou mais noites do mesmo quarto/plano sob um hold_id.
 * Expira apos o TTL (liberando o estoque) ou vira reserva firme via confirm.
 * Apenas um hold ativo por noite/quarto (constraint de exclusao no banco).</p>
 */
@Entity
@Table(name = "hold")
public class Hold extends PanacheEntityBase {

    public enum Status {
        ACTIVE, EXPIRED, CONFIRMED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    public UUID id;

    /** Agrupa todas as noites de um mesmo hold (operacao atomica para o cliente). */
    @Column(name = "hold_id", nullable = false)
    public UUID holdId;

    @Column(name = "api_client_id", nullable = false)
    public UUID apiClientId;

    @Column(name = "room_type_id", nullable = false)
    public long roomTypeId;

    @Column(name = "rate_plan_id", nullable = false)
    public long ratePlanId;

    @Column(name = "stay_date", nullable = false)
    public java.time.LocalDate stayDate;

    @Column(nullable = false)
    public int allotment;

    @Column(name = "expires_at", nullable = false)
    public Instant expiresAt;

    @Column(name = "confirmed_at")
    public Instant confirmedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public Status status;

    public static Hold create(final UUID holdId, final UUID apiClientId,
                    final long roomTypeId, final long ratePlanId,
                    final java.time.LocalDate stayDate, final int allotment,
                    final Instant expiresAt) {
        final var hold = new Hold();
        hold.holdId = holdId;
        hold.apiClientId = apiClientId;
        hold.roomTypeId = roomTypeId;
        hold.ratePlanId = ratePlanId;
        hold.stayDate = stayDate;
        hold.allotment = allotment;
        hold.expiresAt = expiresAt;
        hold.status = Status.ACTIVE;
        return hold;
    }
}
