package com.demorgs.audit.kafka;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;

class KafkaConfigTest {

	@Test
	void unavailableDatabaseIsADatabaseFailure() {
		Exception exception = new RuntimeException(new DataAccessResourceFailureException("down"));

		assertThat(KafkaConfig.isDatabaseFailure(exception)).isTrue();
	}

	@Test
	void rejectedDataIsNotADatabaseFailure() {
		Exception exception = new RuntimeException(new DataIntegrityViolationException("bad value"));

		assertThat(KafkaConfig.isDatabaseFailure(exception)).isFalse();
		assertThat(KafkaConfig.isDatabaseFailure(new IllegalArgumentException())).isFalse();
	}

}
