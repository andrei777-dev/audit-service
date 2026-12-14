package com.demorgs.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class BetAuditSchemaTest {

	private static final String INSERT = """
			INSERT INTO audit.bet_audit (event_id, bet_id, event_type, payload)
			VALUES (?, ?, 'bet.placed', '{"stake": 10}'::jsonb)
			ON CONFLICT (event_id) DO NOTHING
			""";

	@Autowired
	private JdbcClient jdbcClient;

	@Test
	void migrationIsApplied() {
		Boolean success = jdbcClient
				.sql("SELECT success FROM audit.flyway_schema_history WHERE version = '1'")
				.query(Boolean.class)
				.single();

		assertThat(success).isTrue();
	}

	@Test
	void insertStoresTheEvent() {
		UUID eventId = UUID.randomUUID();

		int inserted = insert(eventId);

		assertThat(inserted).isEqualTo(1);
		assertThat(eventTypeOf(eventId)).isEqualTo("bet.placed");
	}

	@Test
	void duplicateEventIdIsIgnored() {
		UUID eventId = UUID.randomUUID();
		insert(eventId);

		int inserted = insert(eventId);

		assertThat(inserted).isZero();
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"UPDATE audit.bet_audit SET event_type = 'bet.settled'",
			"DELETE FROM audit.bet_audit",
			"TRUNCATE audit.bet_audit"
	})
	void changingTheLogIsRejected(String statement) {
		UUID eventId = UUID.randomUUID();
		insert(eventId);

		assertThatThrownBy(() -> jdbcClient.sql(statement).update())
				.isInstanceOf(DataAccessException.class)
				.hasMessageContaining("append-only");
		assertThat(eventTypeOf(eventId)).isEqualTo("bet.placed");
	}

	private int insert(UUID eventId) {
		return jdbcClient.sql(INSERT)
				.params(eventId, UUID.randomUUID())
				.update();
	}

	private String eventTypeOf(UUID eventId) {
		return jdbcClient.sql("SELECT event_type FROM audit.bet_audit WHERE event_id = ?")
				.param(eventId)
				.query(String.class)
				.single();
	}

}
