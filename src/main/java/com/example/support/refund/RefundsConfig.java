package com.example.support.refund;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.example.support.order.Order;
import com.example.support.order.OrderRepository;
import com.example.support.ticket.TriagedTicket;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.SelectionPolicy;
import org.springframework.ai.agent.chatclient.ChatClientAgent;
import org.springframework.ai.agent.graph.GraphAgent;
import org.springframework.ai.agent.graph.builtins.AgentNodes;
import org.springframework.ai.agent.serialization.SerializableStorage.Key;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.graph.Graph;
import org.springframework.ai.graph.Node;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

import static org.springframework.ai.agent.ExecutionContextPropagation.ISOLATED;

/**
 * The refunds specialist: one agent for the support desk, a whole graph inside.
 */
@Configuration
public class RefundsConfig {

	/** Shared between the nodes of the graph, for what does not travel along the edges. */
	private static final Key<RefundCase> CASE = Key.of("refund-case", RefundCase.class);

	@Bean
	public Agent<TriagedTicket, String> refundsAgent(OrderRepository orders, Agent<RefundCase, Opinion> policyAnalyst,
			Agent<RefundCase, Opinion> riskAnalyst, Agent<RefundCase, Opinion> loyaltyAnalyst,
			Agent<Dossier, RefundDecision> refundDecider, Agent<ReplyBrief, String> replyWriter) {

		// Plain code: looking up an order needs no model. It also checks who owns the order.
		Node<TriagedTicket, RefundCase> openCase = AgentNodes.builder("open-case")
			.inputType(TriagedTicket.class)
			.outputType(RefundCase.class)
			.action((request, context) -> {
				String orderId = request.triage().orderId();
				Order order = (orderId == null ? null
						: orders.findById(orderId)
							.filter(found -> found.customerId().equals(request.ticket().customerId()))
							.orElse(null));
				RefundCase refundCase = new RefundCase(request, order);
				context.getStorage().set(CASE, refundCase);
				return refundCase;
			})
			.build();

		// Fan-out: three agents at the same time. Fan-in: the combiner joins their outputs,
		// which come in the order of the nodes, whichever finished first.
		Node<RefundCase, Assessment> analysts = AgentNodes.parallel("analysts",
				List.of(AgentNodes.subAgent("policy", policyAnalyst), AgentNodes.subAgent("risk", riskAnalyst),
						AgentNodes.subAgent("loyalty", loyaltyAnalyst)),
				SelectionPolicy.<Opinion>all(),
				opinions -> new Assessment(opinions.get(0), opinions.get(1), opinions.get(2)), Assessment.class);

		Node<Assessment, RefundDecision> decide = AgentNodes.builder("decide")
			.inputType(Assessment.class)
			.outputType(RefundDecision.class)
			.action((assessment, context) -> {
				Dossier dossier = new Dossier(context.getStorage().get(CASE), assessment);
				return refundDecider.nestedResult(dossier, context, "decide", ISOLATED).output();
			})
			.build();

		Node<RefundDecision, String> reply = AgentNodes.builder("reply")
			.inputType(RefundDecision.class)
			.outputType(String.class)
			.action((decision, context) -> {
				ReplyBrief brief = new ReplyBrief(context.getStorage().get(CASE), decision);
				return replyWriter.nestedResult(brief, context, "reply", ISOLATED).output();
			})
			.build();

		Graph<TriagedTicket, String> graph = Graph.builder()
			.inputType(TriagedTicket.class)
			.outputType(String.class)
			.build(g -> g.edge(g.start, openCase)
				.edge(openCase, g.end, refundCase -> refundCase.order() == null,
						refundCase -> "I could not find that order in your account. Which order number is it about?")
				.edge(openCase, analysts)
				.edge(analysts, decide)
				.edge(decide, reply)
				.edge(reply, g.end));

		return GraphAgent.builder(graph).name("refunds").build();
	}

	@Bean
	public Agent<RefundCase, Opinion> policyAnalyst(ChatModel chatModel,
			@Value("classpath:refund-policy.md") Resource policy) throws IOException {
		return analyst(chatModel, "You check refund requests against this policy, and nothing else:\n\n"
				+ policy.getContentAsString(StandardCharsets.UTF_8));
	}

	@Bean
	public Agent<RefundCase, Opinion> riskAnalyst(ChatModel chatModel, CustomerTools customerTools) {
		return analyst(chatModel, """
				You look for signs of refund abuse, and nothing else. First call your tool to check \
				the refund history of the customer. \
				One old refund is not a sign of abuse.""", customerTools);
	}

	@Bean
	public Agent<RefundCase, Opinion> loyaltyAnalyst(ChatModel chatModel, CustomerTools customerTools) {
		return analyst(chatModel, """
				You judge whether keeping this customer happy is worth the refund, and nothing else. \
				First call your tool to check their order history.""", customerTools);
	}

	@Bean
	public Agent<Dossier, RefundDecision> refundDecider(ChatModel chatModel) {
		ChatClient chatClient = ChatClient.builder(chatModel).defaultSystem("""
				You decide on refund requests from the opinions of three analysts. \
				The policy analyst has the last word, unless the risk analyst reports abuse.""").build();
		return ChatClientAgent.builder(chatClient)
			.inputType(Dossier.class, Dossier::toPrompt)
			.outputType(RefundDecision.class)
			.build();
	}

	@Bean
	public Agent<ReplyBrief, String> replyWriter(ChatModel chatModel) {
		ChatClient chatClient = ChatClient.builder(chatModel).defaultSystem("""
				You write the reply of Acme Store to a customer who asked for a refund, in at most four short \
				sentences of plain text. State the decision and its reason. Never mention analysts or internal \
				opinions.""").build();
		return ChatClientAgent.builder(chatClient).inputType(ReplyBrief.class, ReplyBrief::toPrompt).build();
	}

	private static Agent<RefundCase, Opinion> analyst(ChatModel chatModel, String systemPrompt, Object... tools) {
		ChatClient chatClient = ChatClient.builder(chatModel).defaultSystem(systemPrompt).defaultTools(tools).build();
		return ChatClientAgent.builder(chatClient)
			.inputType(RefundCase.class, RefundCase::toPrompt)
			.outputType(Opinion.class)
			.build();
	}

}
