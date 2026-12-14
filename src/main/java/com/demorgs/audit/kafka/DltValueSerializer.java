package com.demorgs.audit.kafka;

import java.nio.charset.StandardCharsets;

import org.apache.kafka.common.serialization.Serializer;

/**
 * Writes a failed message to the DLT unchanged. The value is the original bytes when
 * deserialization failed, or a {@link BetMessage} when processing failed.
 */
public class DltValueSerializer implements Serializer<Object> {

	@Override
	public byte[] serialize(String topic, Object data) {
		return switch (data) {
			case null -> null;
			case byte[] bytes -> bytes;
			case BetMessage message -> message.raw().getBytes(StandardCharsets.UTF_8);
			default -> throw new IllegalArgumentException("Unsupported value type: " + data.getClass().getName());
		};
	}

}
