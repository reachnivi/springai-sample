package com.example.support;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import com.example.support.ticket.SupportReply;
import com.example.support.ticket.Ticket;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.sdk.common.CompletableResultCode;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SpanExporter;
import org.junit.jupiter.api.Test;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.InteractionRequiredException;
import org.springframework.ai.agent.RunIdentification;
import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

@SupportTest
@Import(TracingTests.RecordingConfig.class)
@TestPropertySource(properties = { "support.tracing.include-content=true", "management.tracing.sampling.probability=1" })
class TracingTests {

	@Autowired
	private ScriptedChatModel model;

	@Autowired
	private Agent<Ticket, SupportReply> supportDesk;

	@Autowired
	private Spans spans;

	@Autowired
	private SdkTracerProvider tracing;

	@Autowired
	private ObservationRegistry observations;

	@Test
	void spansAreNestedLikeTheCalls() {
		script("MIXED", "1003");
		this.model.replyWithToolCall("orders", "{\"input\": \"Where is 1003?\"}")
			.replyWithToolCall("findOrder", "{\"orderId\": \"1003\"}")
			.reply("In transit.")
			.reply("It is on its way.");

		ask("Where is 1003? And do you ship abroad?");

		assertThat(exported().paths()).containsExactly("support-desk > triage",
				"support-desk > supervisor > orders > supervisor/orders > findOrder",
				"support-desk > supervisor > orders > supervisor/orders", "support-desk > supervisor > orders",
				"support-desk > supervisor", "support-desk");
	}

	@Test
	void parallelAgentsBelongToTheAgentThatStartedThem() {
		refund("1001");

		ask("I want to return order 1001");

		assertThat(exported().paths()).contains("support-desk > refunds > refunds/analysts[policy]/policy",
				"support-desk > refunds > refunds/analysts[risk]/risk", "support-desk > refunds > refunds/decide",
				"support-desk > refunds > refunds/reply > refunds/reply/review");
	}

	@Test
	void theRunBelongsToWhateverStartedIt() {
		script("ORDER", "1003");
		this.model.replyWithToolCall("findOrder", "{\"orderId\": \"1003\"}").reply("In transit.");

		Observation.createNotStarted("request", this.observations).observe(() -> ask("Where is 1003?"));

		assertThat(exported().paths()).containsExactly("request > support-desk > triage",
				"request > support-desk > orders > findOrder", "request > support-desk > orders", "request > support-desk",
				"request");
	}

	@Test
	void everySpanNamesTheConversationAndTheCustomer() {
		script("ORDER", "1003");
		this.model.replyWithToolCall("findOrder", "{\"orderId\": \"1003\"}").reply("In transit.");

		ask("Where is 1003?");

		assertThat(exported().attributes("gen_ai.conversation.id")).hasSize(4).containsOnly("session");
		assertThat(exported().attributes("user.id")).hasSize(4).containsOnly("C-1");
	}

	@Test
	void waitingForTheManagerIsNotAnError() {
		refund("1002");

		assertThatExceptionOfType(InteractionRequiredException.class)
			.isThrownBy(() -> ask("My espresso machine from order 1002 is broken"));

		SpanData run = exported().finished.getLast();
		assertThat(run.getStatus().getStatusCode()).isEqualTo(StatusCode.UNSET);
		assertThat(run.getAttributes().get(AttributeKey.stringKey("agent.interrupted"))).isEqualTo("true");
		assertThat(run.getAttributes().get(AttributeKey.stringKey("gen_ai.output.messages"))).contains("Espresso machine");
	}

	private void refund(String orderId) {
		script("REFUND", orderId);
		for (String analyst : List.of("You check refund requests", "You look for signs", "You judge whether keeping")) {
			this.model.replyWhen(analyst, "{\"rationale\": \"Fine\", \"inFavour\": true}");
		}
		this.model.replyWhen("You decide on refund requests", "{\"reason\": \"In time\", \"approved\": true}");
		this.model.replyWhen("You review replies", "{\"feedback\": \"\", \"accepted\": true}");
		this.model.replyWhen("You write the reply", "You get your money back.");
	}

	private void script(String category, String orderId) {
		this.model.replyWhen("You triage", """
				{"category": "%s", "sentiment": "NEUTRAL", "orderId": "%s", "summary": "A question"}"""
			.formatted(category, orderId));
	}

	private void ask(String message) {
		this.supportDesk.result(new Ticket("C-1", message), RunIdentification.forSession("session"));
	}

	private Spans exported() {
		this.tracing.forceFlush().join(10, TimeUnit.SECONDS);
		return this.spans;
	}

	/** Gets the spans that would go to Langfuse, in the order in which they end. */
	static class Spans implements SpanExporter {

		private final List<SpanData> finished = new CopyOnWriteArrayList<>();

		@Override
		public CompletableResultCode export(Collection<SpanData> spans) {
			this.finished.addAll(spans);
			return CompletableResultCode.ofSuccess();
		}

		@Override
		public CompletableResultCode flush() {
			return CompletableResultCode.ofSuccess();
		}

		@Override
		public CompletableResultCode shutdown() {
			return CompletableResultCode.ofSuccess();
		}

		private List<String> paths() {
			return this.finished.stream().map(this::path).toList();
		}

		private List<String> attributes(String key) {
			return this.finished.stream().map(span -> span.getAttributes().get(AttributeKey.stringKey(key))).toList();
		}

		private String path(SpanData span) {
			return this.finished.stream()
				.filter(other -> other.getSpanId().equals(span.getParentSpanId()))
				.findFirst()
				.map(parent -> path(parent) + " > ")
				.orElse("") + span.getName();
		}

	}

	@TestConfiguration
	static class RecordingConfig {

		@Bean
		Spans spans() {
			return new Spans();
		}

	}

}
