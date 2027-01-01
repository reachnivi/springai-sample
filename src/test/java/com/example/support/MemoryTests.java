package com.example.support;

import java.util.List;

import com.example.support.ticket.SupportReply;
import com.example.support.ticket.Ticket;
import org.junit.jupiter.api.Test;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.RunIdentification;
import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.session.SessionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SupportTest
@TestPropertySource(properties = { "support.memory.max-turns=2", "support.memory.keep-turns=1" })
class MemoryTests {

	@Autowired
	private ScriptedChatModel model;

	@Autowired
	private Agent<Ticket, SupportReply> supportDesk;

	@Autowired
	private SessionService sessions;

	@Test
	void aFollowUpSeesTheConversation() {
		say("s1", "Where is my desk lamp?", "It is in transit.");
		say("s1", "When does it arrive?", "Within two days.");

		// Both triage and the specialist can tell what "it" is
		assertThat(this.model.getPrompts().get(2).getContents()).contains("desk lamp", "in transit");
		assertThat(this.model.getPrompts().get(3).getContents()).contains("desk lamp", "in transit");
	}

	@Test
	void sessionsAreSeparate() {
		say("s1", "Where is my desk lamp?", "It is in transit.");
		say("s2", "When does it arrive?", "What are you asking about?");

		assertThat(this.model.lastPrompt().getContents()).doesNotContain("desk lamp");
	}

	@Test
	void onlyWhatWasSaidIsRemembered() {
		say("s1", "Where is my desk lamp?", "It is in transit.");

		assertThat(this.sessions.getActiveMessages("s1")).extracting(Message::getText)
			.containsExactly("Where is my desk lamp?", "It is in transit.");
	}

	@Test
	void longConversationsAreSummarized() {
		say("s1", "First question", "First answer");
		say("s1", "Second question", "Second answer");
		script("Third answer");
		this.model.reply("SUMMARY of the first turns");
		ask("s1", "Third question");

		List<String> remembered = this.sessions.getActiveMessages("s1").stream().map(Message::getText).toList();
		assertThat(remembered).anyMatch(text -> text.contains("SUMMARY of the first turns"))
			.contains("Third question", "Third answer")
			.doesNotContain("First question", "Second question");
	}

	private void say(String session, String message, String answer) {
		script(answer);
		ask(session, message);
	}

	private void script(String answer) {
		this.model.reply("""
				{"category": "GENERAL", "sentiment": "NEUTRAL", "orderId": null, "summary": "A question"}""").reply(answer);
	}

	private void ask(String session, String message) {
		this.supportDesk.result(new Ticket("C-1", message), RunIdentification.forSession(session));
	}

}
