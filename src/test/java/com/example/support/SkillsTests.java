package com.example.support;

import com.example.support.ticket.SupportReply;
import com.example.support.ticket.Ticket;
import org.junit.jupiter.api.Test;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

@SupportTest
class SkillsTests {

	@Autowired
	private ScriptedChatModel model;

	@Autowired
	private Agent<Ticket, SupportReply> supportDesk;

	@Test
	void onlyTheDescriptionsAreThereFromTheStart() {
		this.model.reply("""
				{"category": "TECHNICAL", "sentiment": "NEUTRAL", "orderId": null, "summary": "Orange light"}""")
			.replyWithToolCall("Skill", "{\"command\": \"descaling\"}")
			.reply("Switch it off first.");

		this.supportDesk.result(new Ticket("C-1", "My espresso machine shows an orange light"));

		Prompt first = this.model.getPrompts().get(1);
		assertThat(skillTool(first)).contains("descaling", "warranty-claim", "damaged-delivery", "orange light is on");
		assertThat(skillTool(first) + first.getContents()).doesNotContain("Never use vinegar");

		Prompt second = this.model.getPrompts().get(2);
		assertThat(second.getInstructions().getLast().toString()).contains("Never use vinegar");
	}

	private static String skillTool(Prompt prompt) {
		return ((ToolCallingChatOptions) prompt.getOptions()).getToolCallbacks()
			.stream()
			.map(tool -> tool.getToolDefinition())
			.filter(tool -> tool.name().equals("Skill"))
			.findFirst()
			.orElseThrow()
			.description();
	}

}
