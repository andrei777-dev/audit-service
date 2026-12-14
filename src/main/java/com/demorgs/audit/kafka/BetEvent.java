package com.demorgs.audit.kafka;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** A message of topic {@code bets}. Unknown fields are ignored here and kept in the raw payload. */
public record BetEvent(
		@NotNull UUID eventId,
		@NotNull @Pattern(regexp = "bet\\.placed|bet\\.settled") String eventType,
		@NotNull Instant occurredAt,
		@NotNull UUID betId,
		String playerId,
		Integer siteId,
		Integer gameId,
		String currency,
		BigDecimal stake,
		BigDecimal winAmount,
		String status,
		String transactionId) {
}
