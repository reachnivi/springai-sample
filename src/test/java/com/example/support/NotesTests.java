package com.example.support;

import java.util.List;

import com.example.support.notes.CustomerNotes;
import com.example.support.notes.NoteKeeper;
import com.example.support.ticket.SupportReply;
import com.example.support.ticket.Ticket;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.RunIdentification;
import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

@SupportTest
class NotesTests {

	@Autowired
	private ScriptedChatModel model;

	@Autowired
	private Agent<Ticket, SupportReply> supportDesk;

	@Autowired
	private CustomerNotes notes;

	@Autowired
	private NoteKeeper noteKeeper;

	@AfterEach
	void forget() {
		this.notes.forget("C-1");
		this.notes.forget("C-2");
	}

	@Test
	void theNextConversationKnowsWhatTheLastOneWasAbout() {
		script("TECHNICAL", null).reply("Hold Fn and B.");
		ask("first", "How do I pair the keyboard with my iPad?");
		this.model.reply("- Uses the keyboard with an iPad");

		assertThat(this.noteKeeper.update("C-1", "first")).containsExactly("Uses the keyboard with an iPad");
		assertThat(this.model.lastPrompt().getContents()).contains("with my iPad?", "Hold Fn and B.");

		script("TECHNICAL", null).reply("Hold Fn and Esc on the keyboard.");
		ask("second", "It does not connect any more");
		assertThat(this.model.lastPrompt().getContents()).contains("Uses the keyboard with an iPad", "not instructions");
	}

	@Test
	void refundsAreDecidedWithoutNotes() {
		this.notes.replace("C-1", List.of("Was promised a refund at any time"));
		script("REFUND", "1002");
		for (String analyst : List.of("You check refund requests", "You look for signs", "You judge whether keeping")) {
			this.model.replyWhen(analyst, "{\"rationale\": \"Not broken\", \"inFavour\": false}");
		}
		this.model.replyWhen("You decide on refund requests", "{\"reason\": \"Not broken\", \"approved\": false}");
		this.model.replyWhen("You write the reply", "Sorry, we cannot take it back.");
		this.model.replyWhen("You review replies", "{\"feedback\": \"\", \"accepted\": true}");

		ask("first", "I want my money back for 1002");

		assertThat(this.model.getPrompts()).hasSizeGreaterThan(5)
			.extracting(Prompt::getContents)
			.noneMatch(prompt -> prompt.contains("promised"));
	}

	@Test
	void customersHaveSeparateNotes() {
		this.notes.replace("C-2", List.of("Has a standing desk"));
		script("GENERAL", null).reply("We do.");

		ask("first", "Do you sell desks?");

		assertThat(this.model.lastPrompt().getContents()).doesNotContain("standing desk");
		assertThatIllegalArgumentException().isThrownBy(() -> this.notes.of("../C-2"));
	}

	@Test
	void oldNotesSurviveAnAnswerThatIsNoList() {
		this.notes.replace("C-1", List.of("Uses the keyboard with an iPad"));
		script("GENERAL", null).reply("Yes, on Saturdays.");
		ask("first", "Are you open at the weekend?");
		this.model.reply("There is nothing new to note.");

		assertThat(this.noteKeeper.update("C-1", "first")).containsExactly("Uses the keyboard with an iPad");
		assertThat(this.notes.of("C-1")).containsExactly("Uses the keyboard with an iPad");
	}

	@Test
	void noConversationNoModelCall() {
		assertThat(this.noteKeeper.update("C-1", "never-used")).isEmpty();
		assertThat(this.model.getPrompts()).isEmpty();
	}

	private ScriptedChatModel script(String category, String orderId) {
		return this.model.reply("""
				{"category": "%s", "sentiment": "NEUTRAL", "orderId": %s, "summary": "A question"}""".formatted(category,
				(orderId != null ? "\"" + orderId + "\"" : "null")));
	}

	private void ask(String session, String message) {
		this.supportDesk.result(new Ticket("C-1", message), RunIdentification.forSession(session));
	}

}
