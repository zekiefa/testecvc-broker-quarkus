package br.com.cvc.broker.api.dto;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Requisição para criar um hold (bloqueio temporário de estoque).
 */
public record HoldRequest(UUID apiClientId, long roomTypeId, long ratePlanId,
                LocalDate checkIn, LocalDate checkOut, int allotmentPerNight) {
}
