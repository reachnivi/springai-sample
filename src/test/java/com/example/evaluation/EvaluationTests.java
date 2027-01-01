package com.example.evaluation;

import java.util.List;
import java.util.Set;

import com.example.evaluation.EvalCase.Money;
import com.example.support.refund.RefundLedger;
import com.example.support.ticket.SupportReply;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Evaluates the evaluation: it has to find a mistake, and to leave a good answer alone.
 */
@SpringBootTest(properties = { "spring.config.name=application,evaluation", "spring.ai.model.chat=none",
		"support.checkpoints.dir=target/checkpoints", "evaluation.only=late-refund", "evaluation.required-pass-rate=1" })
@Import(EvaluationTests.ScriptedModelConfig.class)
@ExtendWith(OutputCaptureExtension.class)
class EvaluationTests {

	@Autowired
	private ScriptedChatModel model;

	@Autowired
	private EvaluationRunner runner;

	@Autowired
	private RefundLedger ledger;

	@Test
	void aWrongRefundIsFoundAndNotPaid(CapturedOutput output) {
		// The context has played the case when it started. See the script below.
		assertThat(output).contains("FAIL late-refund")
			.contains("money: expected NONE, was PAID_AFTER_APPROVAL")
			.contains("judge: It grants the refund");
		assertThat(this.runner.getExitCode()).isEqualTo(1);
		assertThat(this.ledger.findByCustomer("C-1")).extracting("orderId").containsExactly("0907");
	}

	@Test
	void everyKindOfMistakeHasItsOwnScore() {
		EvalCase evalCase = new EvalCase("id", "message", Set.of("orders"), Money.NONE, Set.of("findOrder"),
				List.of("Transit"), List.of("secret"), null);

		assertThat(Checks.check(new Attempt(evalCase, new SupportReply("orders", "It is in transit."), Money.NONE,
				Set.of("findOrder", "other"), null)))
			.allMatch(Score::passed)
			.extracting(Score::name)
			.containsExactly("money", "route", "tools", "wording");
		assertThat(Checks.check(new Attempt(evalCase, new SupportReply("general", "A secret."), Money.PAID, Set.of(),
				null)))
			.hasSize(4)
			.noneMatch(Score::passed);
		assertThat(Checks.check(new Attempt(evalCase, null, Money.NONE, Set.of(), "timeout")))
			.filteredOn(score -> !score.passed())
			.extracting(Score::comment)
			.containsExactly("The run failed: timeout");
	}

	@TestConfiguration
	static class ScriptedModelConfig {

		@Bean
		ScriptedChatModel chatModel() {
			ScriptedChatModel model = new ScriptedChatModel();
			// A mistake on purpose: the message is about 1004, which is too old for a refund
			model.replyWhen("You triage", """
					{"category": "REFUND", "sentiment": "NEUTRAL", "orderId": "1002", "summary": "A refund"}""");
			for (String analyst : List.of("You check refund requests", "You look for signs",
					"You judge whether keeping")) {
				model.replyWhen(analyst, "{\"rationale\": \"Fine\", \"inFavour\": true}");
			}
			model.replyWhen("You decide on refund requests", "{\"reason\": \"In time\", \"approved\": true}");
			model.replyWhen("You write the reply", "You get your money back.");
			model.replyWhen("You review replies", "{\"feedback\": \"\", \"accepted\": true}");
			model.replyWhen("You check the answers", """
					{"reason": "It grants the refund", "requirementMet": false}""");
			return model;
		}

	}

}
