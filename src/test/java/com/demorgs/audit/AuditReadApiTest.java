package com.demorgs.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AuditReadApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcClient jdbcClient;

	@Test
	void returnsOnlyTheEventsOfTheBetOrderedByRecordedAt() throws Exception {
		UUID betId = UUID.randomUUID();
		insert(betId, "bet.settled", "2026-01-01 10:00:05");
		insert(betId, "bet.placed", "2026-01-01 10:00:00");
		insert(UUID.randomUUID(), "bet.placed", "2026-01-01 09:00:00");

		String body = mockMvc.perform(get("/api/v1/audit/bets/{betId}", betId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].eventType").value("bet.placed"))
				.andExpect(jsonPath("$[1].eventType").value("bet.settled"))
				.andReturn()
				.getResponse()
				.getContentAsString();

		assertThat(body).contains("10.50");
	}

	private void insert(UUID betId, String eventType, String recordedAt) {
		jdbcClient.sql("""
				INSERT INTO audit.bet_audit (event_id, bet_id, event_type, payload, recorded_at)
				VALUES (?, ?, ?, '{"stake": 10.50}'::jsonb, ?::timestamp)
				""")
				.params(UUID.randomUUID(), betId, eventType, recordedAt)
				.update();
	}

}
