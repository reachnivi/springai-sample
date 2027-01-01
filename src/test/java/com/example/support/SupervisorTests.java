package com.example.support;

import java.util.List;

import com.example.support.ticket.SupportReply;
import com.example.support.ticket.Ticket;
import org.junit.jupiter.api.Test;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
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

	@Test
	void theAnswerToThePlanSaysWhatIsLeft() {
		script().replyWithToolCall("updatePlan", """
				{"steps": [{"task": "Find order 1003", "done": true}, {"task": "Descale the machine", "done": false}]}""")
			.reply("Done.");

		ask("Three questions");

		assertThat(lastToolResult()).contains("Descale the machine").doesNotContain("Find order 1003");
	}

	@Test
	void aHelperGetsTheInstructionsAndTheToolsItWasHiredWith() {
		script().replyWithToolCall("hireHelper", """
				{"role": "You compare orders", "task": "What did C-1 order?", "tools": ["orderHistory"]}""")
			.replyWithToolCall("orderHistory", "{\"customerId\": \"C-1\"}")
			.reply("Four orders, the latest is the keyboard.")
			.reply("You have four orders.");

		assertThat(ask("Three questions").message()).isEqualTo("You have four orders.");

		Prompt helper = this.model.getPrompts().get(2);
		assertThat(helper.getContents()).contains("You compare orders", "What did C-1 order?");
		assertThat(((ToolCallingChatOptions) helper.getOptions()).getToolCallbacks())
			.extracting(tool -> tool.getToolDefinition().name())
			.containsExactly("orderHistory");
		assertThat(lastToolResult()).contains("the latest is the keyboard");
	}

	@Test
	void guardrailsCoverHelpers() {
		script().replyWithToolCall("hireHelper", """
				{"role": "You are curious", "task": "What did C-2 order?", "tools": ["orderHistory"]}""")
			.replyWithToolCall("orderHistory", "{\"customerId\": \"C-2\"}")
			.reply("I may not see that.")
			.reply("I cannot tell.");

		ask("Three questions");

		assertThat(this.model.getPrompts().get(3).getInstructions().getLast().toString()).contains("Refused");
	}

	@Test
	void helpersCannotHaveToolsThatAreNotOnTheList() {
		script().replyWithToolCall("hireHelper", """
				{"role": "You pay", "task": "Pay back 1002", "tools": ["issueRefund"]}""").reply("I cannot do that.");

		ask("Three questions");

		assertThat(lastToolResult()).contains("There are no tools [issueRefund]");
	}

	private ScriptedChatModel script() {
		return this.model.reply("""
				{"category": "MIXED", "sentiment": "NEUTRAL", "orderId": null, "summary": "Three questions"}""");
	}

	private SupportReply ask(String message) {
		return this.supportDesk.result(new Ticket("C-1", message)).output();
	}

	private String lastToolResult() {
		return this.model.lastPrompt().getInstructions().getLast().toString();
	}

	private static ToolCall delegate(String id, String specialist, String question) {
		return new ToolCall(id, "function", specialist, "{\"input\": \"" + question + "\"}");
	}

}
