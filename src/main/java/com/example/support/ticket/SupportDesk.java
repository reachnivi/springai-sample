package com.example.support.ticket;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.AgentRunResult;
import org.springframework.stereotype.Service;

/**
 * Plain Java calling one agent after the other. It works, but see the "What is missing"
 * section of docs/03-structured-output.md.
 */
@Service
public class SupportDesk {

	private final Agent<Ticket, Triage> triageAgent;

	private final Agent<String, String> supportAgent;

	public SupportDesk(Agent<Ticket, Triage> triageAgent, Agent<String, String> supportAgent) {
		this.triageAgent = triageAgent;
		this.supportAgent = supportAgent;
	}

	public AgentRunResult<String> handle(Ticket ticket) {
		Triage triage = this.triageAgent.result(ticket).output();
		System.out.println("  | " + triage);
		String tone = switch (triage.sentiment()) {
			case NEGATIVE -> "The customer is upset. Look up the order before you reply, and show understanding. ";
			case POSITIVE, NEUTRAL -> "";
		};
		return this.supportAgent.result(tone + "Customer message: " + ticket.message());
	}

}
