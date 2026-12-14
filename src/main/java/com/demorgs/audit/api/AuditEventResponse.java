package com.demorgs.audit.api;

import java.time.LocalDateTime;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonRawValue;

/** One audit event. The payload is written as stored, so amounts keep their precision. */
public record AuditEventResponse(
		UUID eventId,
		UUID betId,
		String eventType,
		LocalDateTime recordedAt,
		@JsonRawValue String payload) {
}
