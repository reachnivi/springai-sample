package com.example.support.agent;

import com.example.support.ticket.SupportReply;
import com.example.support.ticket.Ticket;
import com.example.support.ticket.Triage;
import com.example.support.ticket.Triage.Category;
import com.example.support.ticket.TriagedTicket;
import com.example.support.trace.ConsoleTrace;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.graph.GraphAgent;
import org.springframework.ai.agent.graph.builtins.AgentNodes;
import org.springframework.ai.graph.Graph;
import org.springframework.ai.graph.Node;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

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
			Agent<String, String> generalAgent, Agent<String, String> supervisorAgent, ConsoleTrace trace) {

		// A node with an action of its own, because it keeps the ticket next to the triage
		Node<Ticket, TriagedTicket> triage = AgentNodes.builder("triage")
			.inputType(Ticket.class)
			.outputType(TriagedTicket.class)
			.action((ticket, context) -> new TriagedTicket(ticket,
					triageAgent.nestedResult(ticket, context, "triage", ISOLATED).output()))
			.build();
		Node<String, String> orders = AgentNodes.subAgent("orders", ordersAgent, ISOLATED);
		Node<TriagedTicket, String> refunds = AgentNodes.subAgent("refunds", refundsAgent, ISOLATED);
		Node<String, String> technical = AgentNodes.subAgent("technical", technicalAgent, ISOLATED);
		Node<String, String> general = AgentNodes.subAgent("general", generalAgent, ISOLATED);
		Node<String, String> supervisor = AgentNodes.subAgent("supervisor", supervisorAgent, ISOLATED);

		Graph<Ticket, SupportReply> graph = Graph.builder()
			.inputType(Ticket.class)
			.outputType(SupportReply.class)
			.build(g -> g.edge(g.start, triage)
				// Edges are tried in order: the first whose condition holds is followed
				.edge(triage, orders, ticket -> ticket.is(Category.ORDER), TriagedTicket::toPrompt)
				.conditionalEdge(triage, refunds, ticket -> ticket.is(Category.REFUND))
				.edge(triage, technical, ticket -> ticket.is(Category.TECHNICAL), TriagedTicket::toPrompt)
				.edge(triage, supervisor, ticket -> ticket.is(Category.MIXED), TriagedTicket::toPrompt)
				.transformingEdge(triage, general, TriagedTicket::toPrompt)
				.transformingEdge(orders, g.end, text -> new SupportReply("orders", text))
				.transformingEdge(refunds, g.end, text -> new SupportReply("refunds", text))
				.transformingEdge(technical, g.end, text -> new SupportReply("technical", text))
				.transformingEdge(supervisor, g.end, text -> new SupportReply("supervisor", text))
				.transformingEdge(general, g.end, text -> new SupportReply("general", text)));

		// The listener sees the events of the whole run, nested agents included
		return GraphAgent.builder(graph).name("support-desk").listener(trace).build();
	}

}
