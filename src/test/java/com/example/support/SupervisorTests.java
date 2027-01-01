package com.example.support;

import java.util.List;

import com.example.support.ticket.SupportReply;
import com.example.support.ticket.Ticket;
import org.junit.jupiter.api.Test;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

@SupportTest
class SupervisorTests {

	@Autowired
	private ScriptedChatModel model;

	@Autowired
	private Agent<Ticket, SupportReply> supportDesk;

	@Test
	void delegatesToTwoSpecialistsAndMergesTheirAnswers() {
		this.model.replyWhen("You triage", """
				{"category": "MIXED", "sentiment": "NEUTRAL", "orderId": "1003", "summary": "Two questions"}""");
		this.model.replyWhen("You answer questions about orders", "The lamp is in transit.");
		this.model.replyWhen("You help customers set up", "Hold the pairing button.");
		this.model.reply(AssistantMessage.builder()
			.content("")
			.toolCalls(List.of(delegate("1", "orders", "Where is 1003?"), delegate("2", "technical", "Pair keyboard?")))
			.build());
		this.model.reply("Your lamp is on its way. To pair, hold the button.");

		SupportReply reply = this.supportDesk.result(new Ticket("C-1", "Where is 1003? And how do I pair?")).output();

		assertThat(reply.handledBy()).isEqualTo("supervisor");
		assertThat(this.model.lastPrompt().getInstructions().getLast().toString())
			.contains("The lamp is in transit.", "Hold the pairing button.");
	}

	private static ToolCall delegate(String id, String specialist, String question) {
		return new ToolCall(id, "function", specialist, "{\"input\": \"" + question + "\"}");
	}

}
