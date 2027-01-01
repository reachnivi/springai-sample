package com.example.support;

import com.example.support.order.OrderRepository;
import com.example.support.refund.RefundCase;
import com.example.support.refund.RefundDecision;
import com.example.support.refund.ReplyBrief;
import com.example.support.refund.ReplyWriterConfig;
import com.example.support.ticket.Ticket;
import com.example.support.ticket.Triage;
import com.example.support.ticket.Triage.Category;
import com.example.support.ticket.Triage.Sentiment;
import com.example.support.ticket.TriagedTicket;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.test.ScriptedChatModel;

import static org.assertj.core.api.Assertions.assertThat;

class ReplyWriterTests {

	private static final String REJECTED = "{\"accepted\": false, \"feedback\": \"Say sorry first\"}";

	private static final String ACCEPTED = "{\"accepted\": true, \"feedback\": \"\"}";

	private final ScriptedChatModel model = new ScriptedChatModel();

	private Agent<ReplyBrief, String> replyWriter;

	private ReplyBrief brief;

	@BeforeEach
	void setUp() {
		ReplyWriterConfig config = new ReplyWriterConfig();
		this.replyWriter = config.replyWriter(this.model, config.replyCritic(this.model));
		TriagedTicket request = new TriagedTicket(new Ticket("C-1", "1002 is broken!"),
				new Triage(Category.REFUND, Sentiment.NEGATIVE, "1002", "Broken machine"));
		this.brief = new ReplyBrief(
				new RefundCase(request, new OrderRepository().findById("1002").orElseThrow()),
				new RefundDecision(true, "Defective within 90 days"));
	}

	@Test
	void revisesUntilTheCriticAccepts() {
		this.model.reply("Refund approved.").reply(REJECTED).reply("Sorry! Refund approved.").reply(ACCEPTED);

		assertThat(this.replyWriter.result(this.brief).output()).isEqualTo("Sorry! Refund approved.");
		// The writer saw its own first draft and the feedback. The critic saw neither.
		assertThat(this.model.getPrompts().get(2).getContents()).contains("Refund approved.", "Say sorry first");
		assertThat(this.model.getPrompts().get(3).getContents()).doesNotContain("Say sorry first");
	}

	@Test
	void stopsAfterThreeDrafts() {
		this.model.reply("One").reply(REJECTED).reply("Two").reply(REJECTED).reply("Three").reply(REJECTED);

		assertThat(this.replyWriter.result(this.brief).output()).isEqualTo("Three");
		assertThat(this.model.getPrompts()).hasSize(6);
	}

}
