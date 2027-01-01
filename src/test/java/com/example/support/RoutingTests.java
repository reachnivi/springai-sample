package com.example.support;

import com.example.support.ticket.SupportReply;
import com.example.support.ticket.Ticket;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

@SupportTest
class RoutingTests {

	@Autowired
	private ScriptedChatModel model;

	@Autowired
	private Agent<Ticket, SupportReply> supportDesk;

	@ParameterizedTest
	@CsvSource({ "ORDER, orders", "TECHNICAL, technical", "GENERAL, general",
			"MIXED, supervisor" })
	void triagePicksTheSpecialist(String category, String specialist) {
		this.model.reply(triage(category)).reply("Done.");

		SupportReply reply = this.supportDesk.result(new Ticket("C-1", "Hello")).output();

		assertThat(reply).isEqualTo(new SupportReply(specialist, "Done."));
	}

	@Test
	void specialistsHaveOnlyTheToolsTheyNeed() {
		this.model.reply(triage("ORDER"))
			.replyWithToolCall("findOrder", "{\"orderId\": \"1001\"}")
			.reply("Delivered three days ago.");

		assertThat(this.supportDesk.result(new Ticket("C-1", "Where is 1001?")).output().message())
			.isEqualTo("Delivered three days ago.");
		assertThat(this.model.lastPrompt().getInstructions().getLast().toString()).contains("Wireless keyboard");
	}

	private static String triage(String category) {
		return """
				{"category": "%s", "sentiment": "NEUTRAL", "orderId": null, "summary": "A question"}"""
			.formatted(category);
	}

}
