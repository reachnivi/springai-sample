package com.example.support;

import com.example.support.agent.SupportAgentConfig;
import com.example.support.ticket.Ticket;
import com.example.support.ticket.Triage;
import com.example.support.ticket.Triage.Category;
import com.example.support.ticket.Triage.Sentiment;
import com.example.support.trace.ConsoleTrace;
import org.junit.jupiter.api.Test;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.test.ScriptedChatModel;

import static org.assertj.core.api.Assertions.assertThat;

class TriageAgentTests {

	private final ScriptedChatModel model = new ScriptedChatModel();

	private final Agent<Ticket, Triage> agent = new SupportAgentConfig().triageAgent(this.model, new ConsoleTrace());

	@Test
	void returnsATypedTriage() {
		this.model.reply("""
				{"category": "REFUND", "sentiment": "NEGATIVE", "orderId": "1002", "summary": "Broken machine"}""");

		Triage triage = this.agent.result(new Ticket("C-1", "Order 1002 arrived broken!!")).output();

		assertThat(triage).isEqualTo(new Triage(Category.REFUND, Sentiment.NEGATIVE, "1002", "Broken machine"));
		// The schema derived from the record is part of the prompt
		assertThat(this.model.lastPrompt().getContents()).contains("TECHNICAL", "The request in one neutral sentence");
	}

	@Test
	void acceptsAMissingOrder() {
		this.model.reply("""
				{"category": "GENERAL", "sentiment": "NEUTRAL", "orderId": null, "summary": "Opening hours"}""");

		assertThat(this.agent.result(new Ticket("C-1", "When are you open?")).output().orderId()).isNull();
	}

}
