package br.com.cvc.broker.api.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Hold do cliente autenticado (consulta por agência). Somente leitura.
 */
public record HoldView(UUID holdId, long roomTypeId, long ratePlanId, LocalDate stayDate,
                int allotment, Instant expiresAt, String status, Instant confirmedAt) {
}
