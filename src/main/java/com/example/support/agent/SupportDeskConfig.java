package com.example.support.agent;

import java.util.List;
import java.util.function.Function;

import com.example.support.guard.Guardrails;
import com.example.support.metrics.AgentMetrics;
import com.example.support.notes.CustomerNotes;
import com.example.support.ticket.SupportReply;
import com.example.support.ticket.Ticket;
import com.example.support.ticket.Triage;
import com.example.support.ticket.Triage.Category;
import com.example.support.ticket.TriagedTicket;
import com.example.support.trace.ConsoleTrace;
import com.example.support.tracing.AgentTracing;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.checkpoint.CheckpointFeature;
import org.springframework.ai.agent.graph.GraphAgent;
import org.springframework.ai.agent.graph.builtins.AgentNodes;
import org.springframework.ai.agent.session.SessionFeature;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.graph.Graph;
import org.springframework.ai.graph.Node;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static com.example.support.guard.Guardrails.TICKET;
import static org.springframework.ai.agent.ExecutionContextPropagation.FORKED;
import static org.springframework.ai.agent.ExecutionContextPropagation.ISOLATED;

/**
 * The support desk itself: a graph with agents as nodes. No model decides the order of the
 * steps. Triage produces a value, and ordinary predicates pick the edge to follow.
 */
@Configuration
public class SupportDeskConfig {

	@Bean
	public Agent<Ticket, SupportReply> supportDesk(Agent<Ticket, Triage> triageAgent, Agent<String, String> ordersAgent,
			Agent<TriagedTicket, String> refundsAgent, Agent<String, String> technicalAgent,
			Agent<String, String> generalAgent, Agent<String, String> supervisorAgent, SessionFeature memory,
			CheckpointFeature checkpoints, Guardrails guardrails, AgentMetrics metrics, AgentTracing tracing,
			ConsoleTrace trace, CustomerNotes notes) {

		// A node with an action of its own, because it keeps the ticket next to the triage
		Node<Ticket, TriagedTicket> triage = AgentNodes.builder("triage")
			.inputType(Ticket.class)
			.outputType(TriagedTicket.class)
			.action((ticket, context) -> {
				context.getStorage().set(TICKET, ticket);
				return new TriagedTicket(ticket, triageAgent.nestedResult(ticket, context, "triage", FORKED).output());
			})
			.build();
		Node<String, String> orders = AgentNodes.subAgent("orders", ordersAgent, FORKED);
		Node<TriagedTicket, String> refunds = AgentNodes.subAgent("refunds", refundsAgent, ISOLATED);
		Node<String, String> technical = AgentNodes.subAgent("technical", technicalAgent, FORKED);
		Node<String, String> general = AgentNodes.subAgent("general", generalAgent, FORKED);
		Node<String, String> supervisor = AgentNodes.subAgent("supervisor", supervisorAgent, FORKED);

		// The only node that writes to the shared conversation, and only what was really said:
		// no triage JSON, no tool results, no prompts of ours
		Node<SupportReply, SupportReply> remember = AgentNodes.builder("remember")
			.inputType(SupportReply.class)
			.outputType(SupportReply.class)
			.action((reply, context) -> {
				context.getConversation()
					.appendMessages(context, List.of(new UserMessage(context.getStorage().get(TICKET).message()),
							new AssistantMessage(reply.message())));
				return reply;
			})
			.build();

		// What the specialists read. Refunds are not among them: what a customer once said must
		// not weigh in when money is at stake.
		Function<TriagedTicket, String> prompt = notes::addTo;

		Graph<Ticket, SupportReply> graph = Graph.builder()
			.inputType(Ticket.class)
			.outputType(SupportReply.class)
			.build(g -> g.edge(g.start, triage)
				// Edges are tried in order: the first whose condition holds is followed
				.edge(triage, orders, ticket -> ticket.is(Category.ORDER), prompt)
				.conditionalEdge(triage, refunds, ticket -> ticket.is(Category.REFUND))
				.edge(triage, technical, ticket -> ticket.is(Category.TECHNICAL), prompt)
				.edge(triage, supervisor, ticket -> ticket.is(Category.MIXED), prompt)
				.transformingEdge(triage, general, prompt)
				.transformingEdge(orders, remember, text -> new SupportReply("orders", text))
				.transformingEdge(refunds, remember, text -> new SupportReply("refunds", text))
				.transformingEdge(technical, remember, text -> new SupportReply("technical", text))
				.transformingEdge(supervisor, remember, text -> new SupportReply("supervisor", text))
				.transformingEdge(general, remember, text -> new SupportReply("general", text))
				.edge(remember, g.end));

		// The listener sees the events of the whole run, nested agents included
		return GraphAgent.builder(graph)
			.name("support-desk")
			.enable(memory)
			.enable(checkpoints)
			.enable(guardrails)
			.enable(metrics)
			.enable(tracing)
			.listener(trace)
			.build();
	}

}
