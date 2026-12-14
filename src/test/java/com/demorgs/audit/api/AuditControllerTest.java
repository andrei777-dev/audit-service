package com.demorgs.audit.api;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.demorgs.audit.repository.BetAuditRepository;

@WebMvcTest(AuditController.class)
class AuditControllerTest {

	private static final String URL = "/api/v1/audit/bets/{betId}";

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private BetAuditRepository repository;

	@Test
	void returnsEventsWithPayloadAsJson() throws Exception {
		UUID betId = UUID.randomUUID();
		when(repository.findByBetId(betId)).thenReturn(List.of(new AuditEventResponse(
				UUID.randomUUID(), betId, "bet.placed", LocalDateTime.of(2026, 1, 1, 10, 0), "{\"engine\": \"slots\"}")));

		mockMvc.perform(get(URL, betId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].eventType").value("bet.placed"))
				.andExpect(jsonPath("$[0].payload.engine").value("slots"));
	}

	@Test
	void unknownBetIsNotFound() throws Exception {
		mockMvc.perform(get(URL, UUID.randomUUID()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("AUDIT_NOT_FOUND"));
	}

	@Test
	void invalidUuidIsBadRequest() throws Exception {
		mockMvc.perform(get(URL, "not-a-uuid"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
	}

}
