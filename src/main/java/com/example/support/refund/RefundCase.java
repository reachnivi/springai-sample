package com.example.support.refund;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import com.example.support.order.Order;
import com.example.support.ticket.TriagedTicket;
import org.jspecify.annotations.Nullable;

/**
 * The facts, established by code. Every analyst works from the same ones.
 */
public record RefundCase(TriagedTicket request, @Nullable Order order) {

	public String toPrompt() {
		String delivery = (this.order == null || this.order.deliveredOn() == null ? "not delivered yet"
				: "delivered %d days ago".formatted(ChronoUnit.DAYS.between(this.order.deliveredOn(), LocalDate.now())));
		return """
				%s
				%s, %s""".formatted(this.request.toPrompt(), this.order, delivery);
	}

}
