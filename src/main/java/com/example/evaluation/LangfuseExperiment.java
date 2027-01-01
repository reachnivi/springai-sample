package com.example.evaluation;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.micrometer.observation.Observation;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Makes the evaluation an experiment in Langfuse, next to earlier ones. OpenTelemetry has no
 * standard for that yet, so this is the one class that is made for Langfuse.
 */
@Component
@Profile("langfuse")
class LangfuseExperiment {

	private final String id = UUID.randomUUID().toString();

	private final EvaluationProperties properties;

	private final Tracer tracer;

	private final RestClient langfuse;

	LangfuseExperiment(EvaluationProperties properties, Tracer tracer, @Value("${langfuse.url}") String url,
			@Value("${langfuse.auth}") String auth) {
		this.properties = properties;
		this.tracer = tracer;
		this.langfuse = RestClient.builder()
			.baseUrl(url)
			.defaultHeader(HttpHeaders.AUTHORIZATION, "Basic " + auth)
			.build();
	}

	/**
	 * @param span the current span, root of the trace of the attempt
	 */
	void record(Observation span, Attempt attempt, int repetition, List<Score> scores) {
		TraceContext trace = this.tracer.currentSpan().context();
		EvalCase evalCase = attempt.evalCase();
		span.highCardinalityKeyValue("langfuse.experiment.id", this.id)
			.highCardinalityKeyValue("langfuse.experiment.name", this.properties.name())
			.highCardinalityKeyValue("langfuse.experiment.item.id", evalCase.id() + "-" + repetition)
			.highCardinalityKeyValue("langfuse.experiment.item.root_observation_id", trace.spanId())
			.highCardinalityKeyValue("gen_ai.input.messages", evalCase.message());
		if (evalCase.requirement() != null) {
			span.highCardinalityKeyValue("langfuse.experiment.item.expected_output", evalCase.requirement());
		}
		span.highCardinalityKeyValue("gen_ai.output.messages",
				(attempt.reply() != null ? attempt.reply().message() : String.valueOf(attempt.error())));
		try {
			this.langfuse.post().uri("/api/public/scores").body(scores.stream().map(score -> Map.of(
					"traceId", trace.traceId(),
					"observationId", trace.spanId(),
					"name", score.name(),
					"dataType", "BOOLEAN",
					"value", score.passed() ? 1 : 0,
					"comment", score.comment())).toList()).retrieve().toBodilessEntity();
		}
		catch (RestClientException ex) {
			System.out.println("       [scores not sent to Langfuse] " + ex.getMessage());
		}
	}

}
