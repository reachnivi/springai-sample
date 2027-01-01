package com.example.support.refund;

import java.util.Objects;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.ModelExecutionContext;
import org.springframework.ai.agent.chatclient.ChatClientAgent;
import org.springframework.ai.agent.graph.ModelGraphAgent;
import org.springframework.ai.agent.graph.builtins.AgentNodes;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.graph.Graph;
import org.springframework.ai.graph.Node;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.springframework.ai.agent.ExecutionContextPropagation.ISOLATED;

/**
 * A writer and a critic. The critic sends drafts back until it is satisfied, or until the
 * writer has used up its attempts.
 */
@Configuration
public class ReplyWriterConfig {

	static final int MAX_DRAFTS = 3;

	/**
	 * A {@link ModelGraphAgent} is one agent, with one model, one set of instructions and
	 * one conversation, whose inner loop you draw yourself. Since {@code draft} and
	 * {@code revise} share the conversation, the writer remembers what it wrote.
	 */
	@Bean
	public Agent<ReplyBrief, String> replyWriter(ChatModel chatModel, Agent<Draft, Critique> replyCritic) {

		Node<ReplyBrief, Draft> draft = AgentNodes.builder("draft")
			.inputType(ReplyBrief.class)
			.outputType(Draft.class)
			.actionWithModel((brief, context) -> new Draft(1, brief, write(context, brief.toPrompt())))
			.build();

		// A separate agent with a fresh view: it sees the draft, not how it came about
		Node<Draft, ReviewedDraft> review = AgentNodes.builder("review")
			.inputType(Draft.class)
			.outputType(ReviewedDraft.class)
			.action((text, context) -> new ReviewedDraft(text,
					replyCritic.nestedResult(text, context, "review", ISOLATED).output()))
			.build();

		Node<ReviewedDraft, Draft> revise = AgentNodes.builder("revise")
			.inputType(ReviewedDraft.class)
			.outputType(Draft.class)
			.actionWithModel((reviewed, context) -> new Draft(reviewed.draft().number() + 1, reviewed.draft().brief(),
					write(context, "Your reviewer asks for changes: " + reviewed.critique().feedback()
							+ "\nAnswer with the new reply only.")))
			.build();

		Graph<ReplyBrief, String> graph = Graph.builder()
			.inputType(ReplyBrief.class)
			.outputType(String.class)
			.build(g -> g.edge(g.start, draft)
				.edge(draft, review)
				.edge(review, g.end, ReplyWriterConfig::isFinal, reviewed -> reviewed.draft().text())
				.edge(review, revise)
				.edge(revise, review)); // the cycle

		return ModelGraphAgent.builder(graph, chatModel).name("reply-writer").instructions("""
				You write the reply of Acme Store to a customer who asked for a refund, in at most four short \
				sentences of plain text. State the decision and its reason. Never mention analysts or internal \
				opinions.""").build();
	}

	@Bean
	public Agent<Draft, Critique> replyCritic(ChatModel chatModel) {
		ChatClient chatClient = ChatClient.builder(chatModel).defaultSystem("""
				You review replies before they go out to customers. Accept a reply only if it:
				- states the decision it was asked to communicate, and no other;
				- gives the reason;
				- promises nothing else, such as vouchers, dates or exceptions;
				- is polite, and acknowledges the problem when the customer is upset;
				- does not mention analysts or internal opinions.
				Do not ask for changes of mere taste.""").build();
		return ChatClientAgent.builder(chatClient)
			.inputType(Draft.class, Draft::toPrompt)
			.outputType(Critique.class)
			.build();
	}

	private static boolean isFinal(ReviewedDraft reviewed) {
		return reviewed.critique().accepted() || reviewed.draft().number() == MAX_DRAFTS;
	}

	private static String write(ModelExecutionContext context, String prompt) {
		return Objects.requireNonNull(context.call(new UserMessage(prompt)).getText(), "The model returned no text");
	}

}
