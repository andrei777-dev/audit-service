package com.demorgs.audit.api;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.demorgs.audit.repository.BetAuditRepository;

@RestController
@RequestMapping("/api/v1/audit")
public class AuditController {

	private final BetAuditRepository repository;

	public AuditController(BetAuditRepository repository) {
		this.repository = repository;
	}

	@GetMapping("/bets/{betId}")
	public List<AuditEventResponse> betEvents(@PathVariable UUID betId) {
		List<AuditEventResponse> events = repository.findByBetId(betId);
		if (events.isEmpty()) {
			throw new AuditNotFoundException(betId);
		}
		return events;
	}

}
