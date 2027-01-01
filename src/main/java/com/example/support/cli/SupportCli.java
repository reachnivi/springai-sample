package com.example.support.cli;

import java.util.Comparator;
import java.util.Scanner;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import com.example.support.metrics.AgentMetrics;
import com.example.support.refund.ManagerVerdict;
import com.example.support.refund.RefundProposal;
import com.example.support.ticket.SupportReply;
import com.example.support.ticket.Ticket;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.AgentRunResult;
import org.springframework.ai.agent.InteractionRequiredException;
import org.springframework.ai.agent.RunException;
import org.springframework.ai.agent.RunIdentification;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Talks to the support desk from the terminal: one-shot when the application gets
 * arguments, an interactive prompt otherwise. The same terminal plays the customer and the
 * manager.
 */
@Component
@ConditionalOnProperty(name = "support.cli.enabled", matchIfMissing = true)
class SupportCli implements ApplicationRunner {

	/** The customer typing in this terminal. A real application takes it from the login. */
	private static final String CUSTOMER_ID = "C-1";

	private static final String HELP = """
			Acme Store support. Type a message, or:
			  /new                       start a new conversation
			  /retry                     run the last message again, from where it failed
			  /approve <session> <run>   approve a refund left for later
			  /reject <session> <run>    reject it
			  /stats                     show which agents use the time and the tokens
			  exit""";

	private final Agent<Ticket, SupportReply> supportDesk;

	private final MeterRegistry metrics;

	private final Scanner scanner = new Scanner(System.in);

	private String sessionId = newId();

	private Runnable lastRun = () -> System.out.println("Nothing to retry.");

	SupportCli(Agent<Ticket, SupportReply> supportDesk, MeterRegistry metrics) {
		this.supportDesk = supportDesk;
		this.metrics = metrics;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (!args.getNonOptionArgs().isEmpty()) {
			ask(String.join(" ", args.getNonOptionArgs()));
			return;
		}
		System.out.println(HELP);
		while (true) {
			String line = prompt("\nyou> ");
			String[] words = line.split("\\s+");
			switch (words[0]) {
				case "exit" -> {
					return;
				}
				case "" -> {
				}
				case "/new" -> {
					this.sessionId = newId();
					System.out.println("New conversation.");
				}
				case "/retry" -> this.lastRun.run();
				case "/stats" -> printStats();
				case "/approve", "/reject" -> {
					if (words.length == 3) {
						answer(new RunIdentification(words[1], words[2]), words[0].equals("/approve"));
					}
					else {
						System.out.println(HELP);
					}
				}
				default -> ask(line);
			}
		}
	}

	private void ask(String message) {
		RunIdentification run = new RunIdentification(this.sessionId, newId());
		Ticket ticket = new Ticket(CUSTOMER_ID, message);
		// The same run id again resumes from the last checkpoint instead of starting over
		this.lastRun = () -> execute(() -> this.supportDesk.result(ticket, run));
		this.lastRun.run();
	}

	private void answer(RunIdentification run, boolean approved) {
		ManagerVerdict verdict = (approved ? ManagerVerdict.approve()
				: ManagerVerdict.reject("A manager reviewed the request and declined it"));
		execute(() -> this.supportDesk.resumeResult(run, verdict));
	}

	private void execute(Supplier<AgentRunResult<SupportReply>> attempt) {
		try {
			AgentRunResult<SupportReply> result = attempt.get();
			SupportReply reply = result.output();
			System.out.println("\nacme (" + reply.handledBy() + ")> " + reply.message());
			System.out.println("      [" + result.usage().getTotalTokens() + " tokens]");
		}
		catch (InteractionRequiredException ex) {
			askManager(ex.getRunId(), (RefundProposal) ex.getPayload());
		}
		catch (RunException ex) {
			Throwable cause = (ex.getCause() != null ? ex.getCause() : ex);
			System.out.println("\n[run failed, try /retry] " + cause.getMessage());
		}
		catch (IllegalStateException ex) {
			System.out.println("\n[cannot resume] " + ex.getMessage());
		}
	}

	private void askManager(RunIdentification run, RefundProposal proposal) {
		System.out.printf("%n[manager] Refund %s for order %s (%s)? %s%n", proposal.amount(), proposal.orderId(),
				proposal.item(), proposal.decision().reason());
		switch (prompt("[manager] yes, no or later> ")) {
			case "yes", "y" -> answer(run, true);
			case "no", "n" -> answer(run, false);
			default -> System.out.printf("Left for later, even after a restart: /approve %s %s%n", run.sessionId(),
					run.runId());
		}
	}

	private void printStats() {
		System.out.printf("%n%-36s %6s %8s %8s%n", "agent", "calls", "seconds", "tokens");
		this.metrics.find(AgentMetrics.MODEL_CALLS).timers().stream()
			.sorted(Comparator.comparing(timer -> timer.getId().getTag("agent")))
			.forEach(timer -> {
				String agent = timer.getId().getTag("agent");
				Counter tokens = this.metrics.find(AgentMetrics.MODEL_TOKENS).tag("agent", agent).counter();
				System.out.printf("%-36s %6d %8.1f %8.0f%n", agent, timer.count(), timer.totalTime(TimeUnit.SECONDS),
						(tokens != null ? tokens.count() : 0));
			});
	}

	private String prompt(String text) {
		System.out.print(text);
		System.out.flush();
		return (this.scanner.hasNextLine() ? this.scanner.nextLine().strip() : "exit");
	}

	private static String newId() {
		return UUID.randomUUID().toString().substring(0, 8);
	}

}
