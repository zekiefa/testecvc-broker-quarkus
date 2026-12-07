package br.com.cvc.broker.api.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Reserva firme (hold confirmado) do cliente. Agrupa as noites de um mesmo hold.
 * O broker não guarda preço nem comissão: isso é do serviço de reservas.
 */
public record BookingView(UUID holdId, long roomTypeId, long ratePlanId, LocalDate checkIn,
                LocalDate checkOut, int nights, int allotmentPerNight, Instant confirmedAt) {
}
