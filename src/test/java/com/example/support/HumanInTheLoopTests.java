package com.example.support;

import java.nio.file.Path;
import java.util.function.Consumer;

import com.example.support.refund.ManagerVerdict;
import com.example.support.refund.RefundLedger;
import com.example.support.refund.RefundProposal;
import com.example.support.ticket.SupportReply;
import com.example.support.ticket.Ticket;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.InteractionRequiredException;
import org.springframework.ai.agent.RunException;
import org.springframework.ai.agent.RunIdentification;
import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.ParameterizedTypeReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Every {@link #inNewProcess} block starts the application from scratch. Only the
 * checkpoint directory is shared, as after a restart.
 */
class HumanInTheLoopTests {

	@TempDir
	private Path checkpoints;

	private final RunIdentification run = new RunIdentification("session", "run");

	@Test
	void smallRefundsArePaidAtOnce() {
		inNewProcess(app -> {
			scriptRefundOf("1001", app.model);
			scriptReply(app.model);

			assertThat(app.desk.result(refund("1001"), this.run).output().message()).isEqualTo("The reply.");
			assertThat(app.ledger.findByCustomer("C-1")).extracting("orderId").contains("1001");
		});
	}

	@Test
	void largeRefundsWaitForAManagerEvenAcrossARestart() {
		interruptRefundOf1002();

		inNewProcess(app -> {
			scriptReply(app.model);

			SupportReply reply = app.desk.resumeResult(this.run, ManagerVerdict.approve()).output();

			assertThat(reply).isEqualTo(new SupportReply("refunds", "The reply."));
			assertThat(app.ledger.findByCustomer("C-1")).extracting("orderId").contains("1002");
			// Only the reply and its review: triage, analysts and decision were not repeated
			assertThat(app.model.getPrompts()).hasSize(2);
			assertThat(app.model.getPrompts().get(0).getContents()).contains("refund approved", "Defective");
		});
	}

	@Test
	void rejectedRefundsAreNotPaid() {
		interruptRefundOf1002();

		inNewProcess(app -> {
			scriptReply(app.model);

			app.desk.resumeResult(this.run, ManagerVerdict.reject("No receipt"));

			assertThat(app.ledger.findByCustomer("C-1")).extracting("orderId").doesNotContain("1002");
			assertThat(app.model.getPrompts().get(0).getContents()).contains("refund declined", "No receipt");
		});
	}

	@Test
	void aFailedRunContinuesWhereItStopped() {
		inNewProcess(app -> {
			scriptTriageAndAnalysts("1001", app.model);
			app.model.replyWhen("opinions of three analysts", () -> {
				throw new IllegalStateException("The model provider is down");
			});

			assertThatExceptionOfType(RunException.class)
				.isThrownBy(() -> app.desk.result(refund("1001"), this.run));
		});
		inNewProcess(app -> {
			scriptDecision(app.model);
			scriptReply(app.model);

			assertThat(app.desk.result(refund("1001"), this.run).output().message()).isEqualTo("The reply.");
			assertThat(app.model.getPrompts()).hasSize(3); // decision, reply, review
		});
	}

	private void interruptRefundOf1002() {
		inNewProcess(app -> {
			scriptRefundOf("1002", app.model);

			assertThatExceptionOfType(InteractionRequiredException.class)
				.isThrownBy(() -> app.desk.result(refund("1002"), this.run))
				.satisfies(ex -> assertThat(((RefundProposal) ex.getPayload()).amount()).isEqualByComparingTo("349.00"));
			assertThat(app.ledger.findByCustomer("C-1")).extracting("orderId").doesNotContain("1002");
		});
	}

	private static Ticket refund(String orderId) {
		return new Ticket("C-1", "Order " + orderId + " is broken, I want my money back");
	}

	private static void scriptRefundOf(String orderId, ScriptedChatModel model) {
		scriptTriageAndAnalysts(orderId, model);
		scriptDecision(model);
	}

	private static void scriptTriageAndAnalysts(String orderId, ScriptedChatModel model) {
		String opinion = "{\"inFavour\": true, \"rationale\": \"Fine\"}";
		model.replyWhen("You triage", """
				{"category": "REFUND", "sentiment": "NEGATIVE", "orderId": "%s", "summary": "Wants a refund"}"""
			.formatted(orderId));
		model.replyWhen("against this policy", opinion)
			.replyWhen("refund abuse", opinion)
			.replyWhen("customer happy", opinion);
	}

	private static void scriptDecision(ScriptedChatModel model) {
		model.replyWhen("opinions of three analysts", "{\"approved\": true, \"reason\": \"Defective\"}");
	}

	private static void scriptReply(ScriptedChatModel model) {
		model.replyWhen("You write the reply", "The reply.");
		model.replyWhen("You review replies", "{\"accepted\": true, \"feedback\": \"\"}");
	}

	private void inNewProcess(Consumer<App> test) {
		try (ConfigurableApplicationContext context = new SpringApplicationBuilder(SupportApplication.class,
				SupportTest.ScriptedModelConfig.class)
			.run("--support.cli.enabled=false", "--spring.ai.model.chat=none",
					"--support.checkpoints.dir=" + this.checkpoints)) {
			ObjectProvider<Agent<Ticket, SupportReply>> desk = context
				.getBeanProvider(new ParameterizedTypeReference<Agent<Ticket, SupportReply>>() {
				});
			test.accept(new App(desk.getObject(), context.getBean(ScriptedChatModel.class),
					context.getBean(RefundLedger.class)));
		}
	}

	private record App(Agent<Ticket, SupportReply> desk, ScriptedChatModel model, RefundLedger ledger) {
	}

}
