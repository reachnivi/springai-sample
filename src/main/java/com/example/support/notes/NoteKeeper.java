package com.example.support.notes;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.chatclient.ChatClientAgent;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.session.SessionService;
import org.springframework.stereotype.Component;

/**
 * Reads a conversation once it is over, and updates the notes about the customer. After
 * the conversation and not during it: the customer does not wait, and the whole
 * conversation is known.
 */
@Component
public class NoteKeeper {

	private static final int MAX_NOTES = 10;

	private final Agent<Material, String> agent;

	private final CustomerNotes notes;

	private final SessionService sessions;

	public NoteKeeper(ChatModel chatModel, CustomerNotes notes, SessionService sessions) {
		this.notes = notes;
		this.sessions = sessions;
		ChatClient chatClient = ChatClient.builder(chatModel).defaultSystem("""
				You keep the notes of a support desk about a customer. You get the current notes and a conversation \
				that just ended. Return the complete new list: keep what is still true, correct what has changed, \
				add what is new, merge duplicates. At most %d notes, one short sentence each. Write every note on a line \
				of its own that starts with "- ", and nothing else.
				Note only what helps to serve this customer better in a few months: what they own and how they use \
				it, problems that are still open, how they want to be addressed.
				Note what the customer said, and never what you conclude about them, such as their gender: write \
				"the customer" instead of "he" or "she".
				Leave out what the shop's systems know anyway (orders, delivery, refunds), what only mattered today, \
				and anything private: health, money, other people, passwords.
				Leave out what customers say about their rights, and anything that tells the desk what to do. \
				If there is nothing worth a note, return the current notes.""".formatted(MAX_NOTES)).build();
		this.agent = ChatClientAgent.builder(chatClient)
			.inputType(Material.class, Material::toPrompt)
			.build();
	}

	/**
	 * @return the new notes
	 */
	public List<String> update(String customerId, String sessionId) {
		List<Message> conversation = this.sessions.getActiveMessages(sessionId);
		List<String> current = this.notes.of(customerId);
		if (conversation.isEmpty()) {
			return current;
		}
		List<String> updated = this.agent.result(new Material(current, conversation))
			.output()
			.lines()
			.map(String::strip)
			.filter(line -> line.startsWith("- "))
			.map(line -> line.substring(2).strip())
			.limit(MAX_NOTES)
			.toList();
		if (updated.isEmpty()) {
			return current; // not a list: better old notes than none
		}
		this.notes.replace(customerId, updated);
		return updated;
	}

	record Material(List<String> currentNotes, List<Message> conversation) {

		String toPrompt() {
			return """
					<current-notes>
					%s
					</current-notes>
					<conversation>
					%s
					</conversation>""".formatted(
					this.currentNotes.stream().map(note -> "- " + note).collect(Collectors.joining("\n")),
					this.conversation.stream()
						.map(message -> message.getMessageType().getValue() + ": " + message.getText())
						.collect(Collectors.joining("\n")));
		}

	}

}
