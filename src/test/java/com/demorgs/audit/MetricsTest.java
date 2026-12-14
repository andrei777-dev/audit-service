package com.demorgs.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.web.servlet.MockMvc;

import io.micrometer.core.instrument.MeterRegistry;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "audit.kafka.retry.interval-ms=100")
@AutoConfigureMockMvc
@AutoConfigureMetrics
class MetricsTest {

	private static final Duration TIMEOUT = Duration.ofSeconds(30);

	@Autowired
	private KafkaTemplate<Object, Object> kafkaTemplate;

	@Autowired
	private MeterRegistry meterRegistry;

	@Autowired
	private MockMvc mockMvc;

	@Test
	void countsSavedDuplicateAndDeadLetteredMessages() {
		double saved = count("audit.events.saved");
		double duplicates = count("audit.events.duplicate");
		double deadLetters = count("audit.events.dlt");
		String event = """
				{"eventId": "%s", "eventType": "bet.placed", "occurredAt": "2026-01-01T10:00:00Z", "betId": "%s"}
				""".formatted(UUID.randomUUID(), UUID.randomUUID());

		send(event);
		send(event);
		send("not json {");

		await().atMost(TIMEOUT).untilAsserted(() -> {
			assertThat(count("audit.events.saved") - saved).isEqualTo(1);
			assertThat(count("audit.events.duplicate") - duplicates).isEqualTo(1);
			assertThat(count("audit.events.dlt") - deadLetters).isEqualTo(1);
		});
	}

	@Test
	void prometheusShowsCountersAndConsumerLag() {
		send("not json {");

		// Per-partition lag appears only at the next periodic refresh of the Kafka client metrics.
		await().atMost(Duration.ofSeconds(90)).untilAsserted(() -> assertThat(mockMvc.perform(get("/actuator/prometheus"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString())
				.contains("audit_events_saved_total", "audit_events_duplicate_total", "audit_events_dlt_total",
						"kafka_consumer_fetch_manager_records_consumed_total",
						"kafka_consumer_fetch_manager_records_lag{",
						"kafka_consumer_fetch_manager_records_lag_max"));
	}

	@Test
	void onlyHealthInfoAndPrometheusAreExposed() throws Exception {
		mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
		mockMvc.perform(get("/actuator/info")).andExpect(status().isOk());
		mockMvc.perform(get("/actuator/metrics")).andExpect(status().isNotFound());
		mockMvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
	}

	private void send(String value) {
		kafkaTemplate.send("bets", UUID.randomUUID().toString(), value.getBytes(StandardCharsets.UTF_8)).join();
	}

	private double count(String name) {
		return meterRegistry.get(name).counter().count();
	}

}
