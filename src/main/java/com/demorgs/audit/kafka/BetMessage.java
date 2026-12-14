package com.demorgs.audit.kafka;

/** The parsed event together with the exact JSON it was read from. */
public record BetMessage(String raw, BetEvent event) {
}
