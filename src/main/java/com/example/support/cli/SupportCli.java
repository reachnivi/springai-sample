package com.example.support.cli;

import java.util.Scanner;
import java.util.UUID;

import com.example.support.ticket.SupportReply;
import com.example.support.ticket.Ticket;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.AgentRunResult;
import org.springframework.ai.agent.RunException;
import org.springframework.ai.agent.RunIdentification;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Talks to the support desk from the terminal: one-shot when the application gets arguments, an
 * interactive prompt otherwise.
 */
@Component
@ConditionalOnProperty(name = "support.cli.enabled", matchIfMissing = true)
class SupportCli implements ApplicationRunner {

	/** The customer typing in this terminal. A real application takes it from the login. */
	private static final String CUSTOMER_ID = "C-1";

	private final Agent<Ticket, SupportReply> supportDesk;

	private String sessionId = UUID.randomUUID().toString();

	SupportCli(Agent<Ticket, SupportReply> supportDesk) {
		this.supportDesk = supportDesk;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (!args.getNonOptionArgs().isEmpty()) {
			ask(String.join(" ", args.getNonOptionArgs()));
			return;
		}
		System.out.println("Acme Store support. Type a message, '/new' to start over, or 'exit'.");
		Scanner scanner = new Scanner(System.in);
		while (true) {
			System.out.print("\nyou> ");
			if (!scanner.hasNextLine()) {
				return;
			}
			String line = scanner.nextLine().strip();
			if (line.equalsIgnoreCase("exit")) {
				return;
			}
			if (line.equals("/new")) {
				this.sessionId = UUID.randomUUID().toString();
				System.out.println("New conversation.");
			}
			else if (!line.isEmpty()) {
				ask(line);
			}
		}
	}

	private void ask(String message) {
		try {
			AgentRunResult<SupportReply> result = this.supportDesk.result(new Ticket(CUSTOMER_ID, message),
					RunIdentification.forSession(this.sessionId));
			SupportReply reply = result.output();
			System.out.println("\nacme (" + reply.handledBy() + ")> " + reply.message());
			System.out.println("      [" + result.usage().getTotalTokens() + " tokens]");
		}
		catch (RunException ex) {
			Throwable cause = (ex.getCause() != null ? ex.getCause() : ex);
			System.out.println("\n[run failed] " + cause.getMessage());
		}
	}

}
