package com.demorgs.audit.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.demorgs.audit.api.AuditEventResponse;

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

	/** All events of a bet, oldest first; id breaks ties between equal timestamps. */
	public List<AuditEventResponse> findByBetId(UUID betId) {
		return jdbcClient.sql("""
				SELECT event_id, bet_id, event_type, recorded_at, payload::text AS payload
				FROM audit.bet_audit
				WHERE bet_id = ?
				ORDER BY recorded_at, id
				""")
				.param(betId)
				.query((rs, rowNum) -> new AuditEventResponse(
						rs.getObject("event_id", UUID.class),
						rs.getObject("bet_id", UUID.class),
						rs.getString("event_type"),
						rs.getObject("recorded_at", LocalDateTime.class),
						rs.getString("payload")))
				.list();
	}

}
