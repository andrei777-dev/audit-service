package com.demorgs.audit.kafka;

import java.util.Set;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

import com.demorgs.audit.repository.BetAuditRepository;

@Component
public class BetEventListener {

	private static final Logger log = LoggerFactory.getLogger(BetEventListener.class);

	private final BetAuditRepository repository;

	private final Validator validator;

	private final Counter savedEvents;

	private final Counter duplicateEvents;

	public BetEventListener(BetAuditRepository repository, Validator validator, MeterRegistry meterRegistry) {
		this.repository = repository;
		this.validator = validator;
		this.savedEvents = Counter.builder("audit.events.saved")
				.description("Events written to the audit log")
				.register(meterRegistry);
		this.duplicateEvents = Counter.builder("audit.events.duplicate")
				.description("Events ignored because they were already recorded")
				.register(meterRegistry);
	}

	@KafkaListener(topics = KafkaConfig.TOPIC)
	public void onMessage(ConsumerRecord<String, BetMessage> record) {
		BetMessage message = record.value();
		if (message == null || message.event() == null) {
			throw new IllegalArgumentException("Empty message");
		}
		BetEvent event = message.event();
		Set<ConstraintViolation<BetEvent>> violations = validator.validate(event);
		if (!violations.isEmpty()) {
			throw new ConstraintViolationException(violations);
		}
		if (repository.insert(event.eventId(), event.betId(), event.eventType(), message.raw())) {
			savedEvents.increment();
		}
		else {
			duplicateEvents.increment();
			log.debug("Duplicate event {} ignored", event.eventId());
		}
	}

}
