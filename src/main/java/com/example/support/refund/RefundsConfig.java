package com.example.support.refund;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import com.example.support.order.Order;
import com.example.support.order.OrderRepository;
import com.example.support.ticket.TriagedTicket;
import org.jspecify.annotations.Nullable;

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

	/** In days. The longest one in refund-policy.md. */
	private static final int LONGEST_PERIOD = 90;

	/** Shared between the nodes of the graph, for what does not travel along the edges. */
	private static final Key<RefundCase> CASE = Key.of("refund-case", RefundCase.class);

	private static final Key<RefundProposal> PROPOSAL = Key.of("refund-proposal", RefundProposal.class);

	@Bean
	public Agent<TriagedTicket, String> refundsAgent(OrderRepository orders, RefundLedger ledger,
			@Value("${support.refunds.approval-limit}") BigDecimal approvalLimit,
			Agent<RefundCase, Opinion> policyAnalyst, Agent<RefundCase, Opinion> riskAnalyst,
			Agent<RefundCase, Opinion> loyaltyAnalyst, Agent<Dossier, RefundDecision> refundDecider,
			Agent<ReplyBrief, String> replyWriter) {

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

		Node<Assessment, RefundProposal> decide = AgentNodes.builder("decide")
			.inputType(Assessment.class)
			.outputType(RefundProposal.class)
			.action((assessment, context) -> {
				RefundCase refundCase = context.getStorage().get(CASE);
				RefundDecision decision = refundDecider
					.nestedResult(new Dossier(refundCase, assessment), context, "decide", ISOLATED)
					.output();
				Order order = Objects.requireNonNull(refundCase.order());
				RefundProposal proposal = new RefundProposal(order.id(), order.item(), order.total(), decision);
				context.getStorage().set(PROPOSAL, proposal);
				return proposal;
			})
			.build();

		// Stops the run and hands the proposal to the caller. When the run is resumed, maybe
		// days later in another process, the output of this node is the answer.
		Node<RefundProposal, ManagerVerdict> approve = AgentNodes.interrupt("approve", RefundProposal.class,
				ManagerVerdict.class, proposal -> proposal);

		Node<ManagerVerdict, RefundDecision> applyVerdict = AgentNodes.builder("apply-verdict")
			.inputType(ManagerVerdict.class)
			.outputType(RefundDecision.class)
			.action((verdict, context) -> verdict.approved() ? context.getStorage().get(PROPOSAL).decision()
					: new RefundDecision(false, verdict.reason()))
			.build();

		// Money moves here, in code, once the decision is final
		Node<RefundDecision, RefundDecision> settle = AgentNodes.builder("settle")
			.inputType(RefundDecision.class)
			.outputType(RefundDecision.class)
			.action((decision, context) -> {
				if (decision.approved()) {
					ledger.issue(context.getRunId().runId(),
							Objects.requireNonNull(context.getStorage().get(CASE).order()));
				}
				return decision;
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
				// No opinions needed, and no model that could see it differently
				.edge(openCase, settle, refundCase -> ruledOut(refundCase.order()) != null,
						refundCase -> new RefundDecision(false, ruledOut(refundCase.order())))
				.edge(openCase, analysts)
				.edge(analysts, decide)
				.conditionalEdge(decide, approve,
						proposal -> proposal.decision().approved() && proposal.amount().compareTo(approvalLimit) > 0)
				.transformingEdge(decide, settle, RefundProposal::decision)
				.edge(approve, applyVerdict)
				.edge(applyVerdict, settle)
				.edge(settle, reply)
				.edge(reply, g.end));

		return GraphAgent.builder(graph).name("refunds").build();
	}

	/**
	 * The part of the policy that is only about dates. Models are bad at comparing numbers.
	 * @return why there is no refund, whatever the reason for the request, or null
	 */
	private static @Nullable String ruledOut(Order order) {
		LocalDate deliveredOn = order.deliveredOn();
		if (deliveredOn == null) {
			return "The order has not been delivered yet. It can be refunded once it has arrived";
		}
		if (deliveredOn.isBefore(LocalDate.now().minusDays(LONGEST_PERIOD))) {
			return "It was delivered more than %d days ago. The manufacturer's warranty may still cover it"
				.formatted(LONGEST_PERIOD);
		}
		return null;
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

	private static Agent<RefundCase, Opinion> analyst(ChatModel chatModel, String systemPrompt, Object... tools) {
		ChatClient chatClient = ChatClient.builder(chatModel).defaultSystem(systemPrompt).defaultTools(tools).build();
		return ChatClientAgent.builder(chatClient)
			.inputType(RefundCase.class, RefundCase::toPrompt)
			.outputType(Opinion.class)
			.build();
	}

}
