package br.com.cvc.broker.quoting;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import br.com.cvc.broker.api.dto.AvailabilityResponse;
import br.com.cvc.broker.catalogue.AvailabilityRepository;
import br.com.cvc.broker.exceptions.BrokerException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Hold e confirm de estoque (ADR-005).
 *
 * <p>Um hold bloqueia allotment por noite por um TTL; confirm converte em reserva
 * firme. Apenas um hold ativo por noite/quarto (constraint de exclusao no banco).</p>
 */
@ApplicationScoped
public class HoldService {

    private final HoldRepository holds;
    private final AvailabilityRepository availability;
    private final int holdTtlMinutes;

    public HoldService(final HoldRepository holds,
                    final AvailabilityRepository availability,
                    @ConfigProperty(name = "broker.holds.ttl-minutes", defaultValue = "30") final int holdTtlMinutes) {
        this.holds = holds;
        this.availability = availability;
        this.holdTtlMinutes = holdTtlMinutes;
    }

    /**
     * Cria um hold para o período solicitado.
     *
     * @throws BrokerException se houver estoque insuficiente em qualquer noite
     */
    @Transactional
    public HoldHoldResult createHold(final UUID apiClientId, final long roomTypeId,
                    final long ratePlanId, final LocalDate checkIn, final LocalDate checkOut,
                    final int allotmentPerNight) {
        final var nights = nights(checkIn, checkOut);

        // Verifica estoque disponível em todas as noites antes de criar qualquer hold.
        for (final var date : nights) {
            final var published = this.availability.find(roomTypeId, date, date.plusDays(1));
            final var allotment = published.isEmpty() ? 0 : published.get(0).allotment;
            final var reserved = this.holds.countActiveByNight(roomTypeId, date);
            if (allotment - reserved < allotmentPerNight) {
                throw new BrokerException("insufficient-allotment", 409,
                            "Noite " + date + " tem allotment insuficiente (disponivel " + (allotment - reserved) + ")");
            }
        }

        final var expiresAt = Instant.now().plus(Duration.ofMinutes(this.holdTtlMinutes));
        final var holdId = java.util.UUID.randomUUID();

        final var created = nights.stream()
                        .map(date -> Hold.create(holdId, apiClientId, roomTypeId, ratePlanId, date,
                                        allotmentPerNight, expiresAt))
                        .collect(Collectors.toList());

        created.forEach(this.holds::persist);

        return new HoldHoldResult(holdId, expiresAt, created.size());
    }

    /**
     * Confirma um hold ativo, convertendo-o em reserva firme.
     *
     * @throws BrokerException se o hold nao existir, ja estiver confirmado ou expirado
     */
    @Transactional
    public void confirmHold(final UUID holdId) {
        final var holds = this.holds.findActiveByHoldIdList(holdId);
        if (holds.isEmpty()) {
            throw new BrokerException("hold-not-found", 404, "Hold nao encontrado ou nao esta ativo");
        }
        final var now = Instant.now();
        // O hold agrupa todas as noites: confirmar so a primeira deixaria as outras ativas.
        if (holds.stream().anyMatch(h -> h.expiresAt.isBefore(now))) {
            holds.forEach(h -> h.status = Hold.Status.EXPIRED);
            throw new BrokerException("hold-expired", 410, "Hold expirou");
        }
        holds.forEach(h -> {
            h.status = Hold.Status.CONFIRMED;
            h.confirmedAt = now;
        });
    }

    /** Holds do cliente no período, para consulta/reconciliação por agência. */
    public java.util.List<br.com.cvc.broker.api.dto.HoldView> listByClient(final UUID apiClientId,
                    final LocalDate checkIn, final LocalDate checkOut) {
        return this.holds.findByClient(apiClientId, checkIn, checkOut).stream()
                        .map(h -> new br.com.cvc.broker.api.dto.HoldView(h.holdId, h.roomTypeId,
                                        h.ratePlanId, h.stayDate, h.allotment, h.expiresAt,
                                        h.status.name(), h.confirmedAt))
                        .toList();
    }

    /** Reservas firmes do cliente: noites confirmadas agrupadas por hold. */
    public java.util.List<br.com.cvc.broker.api.dto.BookingView> listBookings(final UUID apiClientId,
                    final LocalDate checkIn, final LocalDate checkOut) {
        final var confirmed = this.holds.findConfirmedByClient(apiClientId, checkIn, checkOut);
        final var byHold = new java.util.LinkedHashMap<UUID, java.util.List<Hold>>();
        for (final var hold : confirmed) {
            byHold.computeIfAbsent(hold.holdId, k -> new java.util.ArrayList<>()).add(hold);
        }
        return byHold.entrySet().stream()
                        .map(e -> {
                            final var nights = e.getValue();
                            final var first = nights.getFirst();
                            final var last = nights.getLast();
                            return new br.com.cvc.broker.api.dto.BookingView(first.holdId,
                                            first.roomTypeId, first.ratePlanId, first.stayDate,
                                            last.stayDate.plusDays(1), nights.size(), first.allotment,
                                            first.confirmedAt);
                        })
                        .toList();
    }

    /** Marca holds vencidos como expirados (libera o estoque). */
    @Transactional
    public void expireHolds() {
        final var expired = this.holds.findExpired();
        expired.forEach(hold -> hold.status = Hold.Status.EXPIRED);
    }

    /** Noites do período [checkIn, checkOut). */
    private static List<LocalDate> nights(final LocalDate checkIn, final LocalDate checkOut) {
        final long count = java.time.temporal.ChronoUnit.DAYS.between(checkIn, checkOut);
        return java.util.stream.IntStream.range(0, (int) count)
                        .mapToObj(i -> checkIn.plusDays(i))
                        .collect(Collectors.toList());
    }

    public record HoldHoldResult(UUID holdId, Instant expiresAt, int nightsCount) {
    }
}
