package com.demorgs.audit.api;

import java.util.UUID;

public class AuditNotFoundException extends RuntimeException {

	public AuditNotFoundException(UUID betId) {
		super("No audit events for bet " + betId);
	}

}
