package com.demorgs.audit.kafka;

import java.nio.charset.StandardCharsets;

import org.apache.kafka.common.serialization.Deserializer;

import tools.jackson.databind.json.JsonMapper;

/** Jackson 3 JSON deserializer that needs no type headers and keeps the raw message. */
public class BetMessageDeserializer implements Deserializer<BetMessage> {

	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	@Override
	public BetMessage deserialize(String topic, byte[] data) {
		if (data == null) {
			return null;
		}
		String raw = new String(data, StandardCharsets.UTF_8);
		return new BetMessage(raw, jsonMapper.readValue(raw, BetEvent.class));
	}

}
