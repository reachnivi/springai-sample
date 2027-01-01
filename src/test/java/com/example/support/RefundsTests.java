package com.example.support;

import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import com.example.support.refund.RefundLedger;
import com.example.support.ticket.SupportReply;
import com.example.support.ticket.Ticket;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

@SupportTest
class RefundsTests {

	@Autowired
	private ScriptedChatModel model;

	@Autowired
	private Agent<Ticket, SupportReply> supportDesk;

	@Autowired
	private RefundLedger ledger;

	@Test
	void analystsWorkAtTheSameTime() {
		CyclicBarrier allThreeCalled = new CyclicBarrier(3);
		triageTo("1001");
		// Each analyst waits for the two others: run one after the other, they would time out
		this.model.replyWhen("against this policy", opinion(true, "Within 30 days", allThreeCalled))
			.replyWhen("refund abuse", opinion(true, "No abuse", allThreeCalled))
			.replyWhen("customer happy", opinion(true, "Regular customer", allThreeCalled));
		this.model.replyWhen("opinions of three analysts", "{\"approved\": true, \"reason\": \"Within 30 days\"}");
		this.model.replyWhen("Decision: refund approved", "Your refund is approved.");
		this.model.replyWhen("You review replies", "{\"accepted\": true, \"feedback\": \"\"}");

		SupportReply reply = this.supportDesk.result(new Ticket("C-1", "I want to return 1001")).output();

		assertThat(reply).isEqualTo(new SupportReply("refunds", "Your refund is approved."));
	}

	@Test
	void ordersOfOtherCustomersAreNotFound() {
		triageTo("2001"); // belongs to C-2

		SupportReply reply = this.supportDesk.result(new Ticket("C-1", "Refund 2001")).output();

		assertThat(reply.message()).startsWith("I could not find that order");
		assertThat(this.model.getPrompts()).hasSize(1); // only triage: no analyst was bothered
	}

	@ParameterizedTest
	@ValueSource(strings = { "1003", "1004" }) // in transit, and delivered 95 days ago
	void nothingIsPaidTooEarlyOrTooLate(String orderId) {
		triageTo(orderId);
		this.model.replyWhen("Decision: refund declined", "Sorry, no.");
		this.model.replyWhen("You review replies", "{\"accepted\": true, \"feedback\": \"\"}");

		SupportReply reply = this.supportDesk.result(new Ticket("C-1", "Refund " + orderId)).output();

		assertThat(reply.message()).isEqualTo("Sorry, no.");
		assertThat(this.ledger.findByCustomer("C-1")).extracting("orderId").doesNotContain(orderId);
		assertThat(this.model.getPrompts()).hasSize(3); // triage, writer and critic: no analyst, no decider
	}

	private void triageTo(String orderId) {
		this.model.replyWhen("You triage", """
				{"category": "REFUND", "sentiment": "NEUTRAL", "orderId": "%s", "summary": "Wants a refund"}"""
			.formatted(orderId));
	}

	private static Supplier<AssistantMessage> opinion(boolean inFavour, String rationale, CyclicBarrier barrier) {
		return () -> {
			try {
				barrier.await(10, TimeUnit.SECONDS);
			}
			catch (Exception ex) {
				throw new IllegalStateException("The analysts did not run in parallel", ex);
			}
			return new AssistantMessage("{\"inFavour\": %s, \"rationale\": \"%s\"}".formatted(inFavour, rationale));
		};
	}

}
