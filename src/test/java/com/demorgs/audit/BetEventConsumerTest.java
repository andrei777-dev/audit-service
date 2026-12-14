package com.demorgs.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.testcontainers.kafka.KafkaContainer;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "audit.kafka.retry.interval-ms=100")
class BetEventConsumerTest {

	private static final Duration TIMEOUT = Duration.ofSeconds(30);

	@Autowired
	private KafkaTemplate<Object, Object> kafkaTemplate;

	@Autowired
	private KafkaContainer kafka;

	@Autowired
	private JdbcClient jdbcClient;

	@Test
	void validEventIsSavedWithItsFullPayload() {
		UUID eventId = UUID.randomUUID();
		UUID betId = UUID.randomUUID();

		send(betId, event(eventId, betId));

		await().atMost(TIMEOUT).untilAsserted(() -> assertThat(rows(betId)).isEqualTo(1));
		String engine = jdbcClient.sql("SELECT payload ->> 'engine' FROM audit.bet_audit WHERE event_id = ?")
				.param(eventId)
				.query(String.class)
				.single();
		assertThat(engine).isEqualTo("slots");
	}

	@Test
	void duplicateEventIsIgnored() {
		UUID betId = UUID.randomUUID();
		String event = event(UUID.randomUUID(), betId);

		send(betId, event);
		send(betId, event);
		// Same key, so same partition: once this one is stored, the duplicate was processed.
		send(betId, event(UUID.randomUUID(), betId));

		await().atMost(TIMEOUT).untilAsserted(() -> assertThat(rows(betId)).isEqualTo(2));
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"not json {",
			"null",
			"{\"eventType\": \"bet.placed\"}",
			"{\"eventId\": \"0b6f1f0e-0000-0000-0000-000000000001\", \"eventType\": \"bet.unknown\", "
					+ "\"occurredAt\": \"2026-01-01T10:00:00Z\", \"betId\": \"0b6f1f0e-0000-0000-0000-000000000002\"}"
	})
	void invalidMessageGoesToDltAndDoesNotBlockThePartition(String invalid) {
		UUID betId = UUID.randomUUID();

		send(betId, invalid);
		send(betId, event(UUID.randomUUID(), betId));

		await().atMost(TIMEOUT).untilAsserted(() -> assertThat(rows(betId)).isEqualTo(1));
		assertThat(deadLetters(betId)).containsExactly(invalid);
	}

	private void send(UUID key, String value) {
		kafkaTemplate.send("bets", key.toString(), value.getBytes(StandardCharsets.UTF_8)).join();
	}

	private String event(UUID eventId, UUID betId) {
		return """
				{"eventId": "%s", "eventType": "bet.placed", "occurredAt": "2026-01-01T10:00:00Z",
				 "betId": "%s", "stake": 10.50, "engine": "slots"}
				""".formatted(eventId, betId);
	}

	private int rows(UUID betId) {
		return jdbcClient.sql("SELECT count(*) FROM audit.bet_audit WHERE bet_id = ?")
				.param(betId)
				.query(Integer.class)
				.single();
	}

	private List<String> deadLetters(UUID key) {
		Map<String, Object> config = Map.of(
				ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
				ConsumerConfig.GROUP_ID_CONFIG, "test-" + UUID.randomUUID(),
				ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
		List<String> values = new ArrayList<>();
		try (var consumer = new KafkaConsumer<>(config, new StringDeserializer(), new StringDeserializer())) {
			consumer.subscribe(List.of("bets.DLT"));
			await().atMost(TIMEOUT).until(() -> {
				consumer.poll(Duration.ofMillis(200)).forEach(record -> {
					if (key.toString().equals(record.key())) {
						values.add(record.value());
					}
				});
				return !values.isEmpty();
			});
		}
		return values;
	}

}
