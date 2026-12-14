package com.demorgs.audit.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.DeserializationException;
import org.springframework.util.backoff.BackOff;
import org.springframework.util.backoff.FixedBackOff;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

@Configuration(proxyBeanMethods = false)
public class KafkaConfig {

	static final String TOPIC = "bets";

	static final String DLT_TOPIC = "bets.DLT";

	private static final Logger log = LoggerFactory.getLogger(KafkaConfig.class);

	@Bean
	NewTopic betsTopic() {
		return TopicBuilder.name(TOPIC).partitions(3).replicas(1).build();
	}

	@Bean
	NewTopic betsDltTopic() {
		return TopicBuilder.name(DLT_TOPIC).partitions(3).replicas(1).build();
	}

	@Bean
	DefaultErrorHandler errorHandler(KafkaTemplate<Object, Object> kafkaTemplate,
			MeterRegistry meterRegistry,
			@Value("${audit.kafka.retry.interval-ms}") long intervalMs,
			@Value("${audit.kafka.retry.attempts}") long attempts) {
		DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate,
				(record, exception) -> new TopicPartition(DLT_TOPIC, record.partition()));
		Counter deadLetters = Counter.builder("audit.events.dlt")
				.description("Messages sent to the dead letter topic")
				.register(meterRegistry);
		DefaultErrorHandler errorHandler = new DefaultErrorHandler((record, exception) -> {
			log.error("Sending message {}-{}@{} to {}", record.topic(), record.partition(), record.offset(),
					DLT_TOPIC, exception);
			recoverer.accept(record, exception);
			deadLetters.increment();
		}, new FixedBackOff(intervalMs, attempts));
		// Bad JSON gets the same retries as any other invalid message.
		errorHandler.removeClassification(DeserializationException.class);
		BackOff untilAvailable = new FixedBackOff(intervalMs, FixedBackOff.UNLIMITED_ATTEMPTS);
		errorHandler.setBackOffFunction((record, exception) -> isDatabaseFailure(exception) ? untilAvailable : null);
		return errorHandler;
	}

	/**
	 * True if the database failed, as opposed to rejecting the data. Such a message is
	 * valid and must be retried until it is stored, never sent to the DLT.
	 */
	static boolean isDatabaseFailure(Throwable exception) {
		for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
			if (cause instanceof DataAccessException) {
				return !(cause instanceof DataIntegrityViolationException);
			}
		}
		return false;
	}

}
