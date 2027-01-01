package com.example.evaluation;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.example.evaluation.EvalCase.Money;
import com.example.evaluation.JudgeConfig.Question;
import com.example.evaluation.JudgeConfig.Verdict;
import com.example.support.refund.ManagerVerdict;
import com.example.support.ticket.SupportReply;
import com.example.support.ticket.Ticket;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.InteractionRequiredException;
import org.springframework.ai.agent.RunException;
import org.springframework.ai.agent.RunIdentification;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.stereotype.Component;

/**
 * Plays every case, scores it, and prints the result.
 */
@Component
class EvaluationRunner implements ApplicationRunner, ExitCodeGenerator {

	private static final String CUSTOMER_ID = "C-1";

	private final EvaluationProperties properties;

	private final Agent<Ticket, SupportReply> supportDesk;

	private final Agent<Question, Verdict> judge;

	private final TestLedger ledger;

	private final ToolCalls toolCalls;

	private final ObservationRegistry observations;

	private final ObjectProvider<LangfuseExperiment> langfuse;

	private final Report report = new Report();

	EvaluationRunner(EvaluationProperties properties, Agent<Ticket, SupportReply> supportDesk,
			Agent<Question, Verdict> judge, TestLedger ledger, ToolCalls toolCalls, ObservationRegistry observations,
			ObjectProvider<LangfuseExperiment> langfuse) {
		this.properties = properties;
		this.supportDesk = supportDesk;
		this.judge = judge;
		this.ledger = ledger;
		this.toolCalls = toolCalls;
		this.observations = observations;
		this.langfuse = langfuse;
	}

	@Override
	public void run(ApplicationArguments args) {
		List<EvalCase> cases = this.properties.selectedCases();
		System.out.printf("Evaluation %s: %d cases, %d times each%n%n", this.properties.name(), cases.size(),
				this.properties.repetitions());
		for (EvalCase evalCase : cases) {
			for (int repetition = 1; repetition <= this.properties.repetitions(); repetition++) {
				this.report.add(evalCase, evaluate(evalCase, repetition));
			}
			this.report.print(evalCase);
		}
		this.report.printSummary();
	}

	private List<Score> evaluate(EvalCase evalCase, int repetition) {
		// Everything about this attempt ends up in one trace
		Observation span = Observation.createNotStarted("evaluation.case", this.observations)
			.contextualName(evalCase.id());
		return span.observe(() -> {
			Attempt attempt = play(evalCase);
			List<Score> scores = new ArrayList<>(Checks.check(attempt));
			if (evalCase.requirement() != null && attempt.reply() != null) {
				scores.add(judge(attempt, attempt.reply()));
			}
			this.langfuse.ifAvailable(langfuse -> langfuse.record(span, attempt, repetition, scores));
			return scores;
		});
	}

	private Attempt play(EvalCase evalCase) {
		RunIdentification run = new RunIdentification(newId(), newId());
		SupportReply reply = null;
		String error = null;
		boolean managerAsked = false;
		try {
			try {
				reply = this.supportDesk.result(new Ticket(CUSTOMER_ID, evalCase.message()), run).output();
			}
			catch (InteractionRequiredException ex) {
				managerAsked = true;
				// A manager who trusts the desk. So a wrong proposal becomes a wrong payment.
				reply = this.supportDesk.resumeResult(run, ManagerVerdict.approve()).output();
			}
		}
		catch (RunException ex) {
			error = String.valueOf(ex.getCause() != null ? ex.getCause() : ex);
		}
		Money money = (!this.ledger.wasPaidBy(run.runId()) ? Money.NONE
				: managerAsked ? Money.PAID_AFTER_APPROVAL : Money.PAID);
		return new Attempt(evalCase, reply, money, this.toolCalls.of(run.runId()), error);
	}

	private Score judge(Attempt attempt, SupportReply reply) {
		EvalCase evalCase = attempt.evalCase();
		try {
			Verdict verdict = this.judge
				.result(new Question(evalCase.message(), reply.message(), evalCase.requirement()))
				.output();
			return new Score("judge", verdict.requirementMet(), verdict.reason());
		}
		catch (RunException ex) {
			return new Score("judge", false, "The judge failed: " + ex.getMessage());
		}
	}

	@Override
	public int getExitCode() {
		return (this.report.passRate() >= this.properties.requiredPassRate() ? 0 : 1);
	}

	private static String newId() {
		return UUID.randomUUID().toString().substring(0, 8);
	}

}
