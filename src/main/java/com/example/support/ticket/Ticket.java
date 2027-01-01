package com.example.support.ticket;

import com.example.support.guard.CardNumbers;

/**
 * Redacted on creation. From here on a ticket travels to models, memory, checkpoints and
 * logs, so there is no later point that covers them all.
 */
public record Ticket(String customerId, String message) {

	public Ticket {
		message = CardNumbers.redact(message);
	}

}
