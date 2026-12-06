package br.com.cvc.broker.api.dto;

import java.time.LocalDate;

/**
 * Requisição para criar um hold (bloqueio temporário de estoque).
 */
public record HoldRequest(long apiClientId, long roomTypeId, long ratePlanId,
                LocalDate checkIn, LocalDate checkOut, int allotmentPerNight) {
}
