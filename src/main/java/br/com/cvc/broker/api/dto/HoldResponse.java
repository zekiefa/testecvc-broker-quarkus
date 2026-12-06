package br.com.cvc.broker.api.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Resposta da criacao de um hold.
 */
public record HoldResponse(UUID holdId, Instant expiresAt, int nightsCount) {
}
