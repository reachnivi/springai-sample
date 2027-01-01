package com.example.support.ticket;

import com.example.support.ticket.Triage.Category;

public record TriagedTicket(Ticket ticket, Triage triage) {

	public boolean is(Category category) {
		return this.triage.category() == category;
	}

	/** What a specialist gets to read. */
	public String toPrompt() {
		return """
				Customer %s wrote: %s
				Triage: %s, sentiment %s, order %s.""".formatted(this.ticket.customerId(), this.ticket.message(),
				this.triage.summary(), this.triage.sentiment(), this.triage.orderId());
	}

}
