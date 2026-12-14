package com.demorgs.audit.repository;

import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class BetAuditRepository {

	private static final String INSERT = """
			INSERT INTO audit.bet_audit (event_id, bet_id, event_type, payload)
			VALUES (?, ?, ?, ?::jsonb)
			ON CONFLICT (event_id) DO NOTHING
			""";

	private final JdbcClient jdbcClient;

	public BetAuditRepository(JdbcClient jdbcClient) {
		this.jdbcClient = jdbcClient;
	}

	/** Returns false if an event with the same id was already recorded. */
	public boolean insert(UUID eventId, UUID betId, String eventType, String payload) {
		return jdbcClient.sql(INSERT)
				.params(eventId, betId, eventType, payload)
				.update() == 1;
	}

}
