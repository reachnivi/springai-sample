package com.example.support.tracing;

import com.example.support.guard.Guardrails;
import com.example.support.ticket.Ticket;
import io.micrometer.common.KeyValues;
import io.micrometer.observation.Observation;
import io.micrometer.observation.Observation.Scope;
import io.micrometer.observation.ObservationRegistry;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.ai.agent.AgentLifecycleHook;
import org.springframework.ai.agent.AttributeKey;
import org.springframework.ai.agent.ExecutionContext;
import org.springframework.ai.agent.ExecutionPipeline;
import org.springframework.ai.agent.Feature;
import org.springframework.ai.agent.InteractionRequiredException;
import org.springframework.ai.agent.model.ModelCallInterceptor;
import org.springframework.ai.agent.tools.ToolCallInterceptor;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Turns a run into a trace: a span for every agent and every tool call, nested the way
 * they called each other. Spring AI adds the spans of the model calls.
 * <p>
 * The attributes follow the OpenTelemetry conventions for generative AI, so this class
 * knows nothing about Langfuse. Any OpenTelemetry backend can show these traces.
 */
@Component
public class AgentTracing implements Feature {

	/** The span of an agent. Agents nested in it, maybe on other threads, inherit it. */
	private static final AttributeKey<Observation> SPAN = AttributeKey.of("agent-span", Observation.class);

	/** The agent that is calling the model on this thread, for {@link ModelCallContent}. */
	private static final ThreadLocal<ExecutionContext> CALLER = new ThreadLocal<>();

	private final ObservationRegistry registry;

	private final boolean includeContent;

	/**
	 * @param includeContent whether prompts, answers and tool results are part of the
	 * trace. They are what makes it useful, and they are customer data.
	 */
	public AgentTracing(ObservationRegistry registry, @Value("${support.tracing.include-content}") boolean includeContent) {
		this.registry = registry;
		this.includeContent = includeContent;
	}

	@Override
	public void install(ExecutionPipeline.Builder pipeline) {
		pipeline.installHook(new AgentSpans());
		pipeline.installInterceptor((ModelCallInterceptor) this::traceModelCall);
		pipeline.installInterceptor((ToolCallInterceptor) this::traceToolCall);
	}

	/** Spring AI starts the span of the call. This makes it a child of the agent. */
	private ChatResponse traceModelCall(ModelCallInterceptor.Joinpoint call, Prompt prompt, ExecutionContext context) {
		CALLER.set(context);
		try (Scope scope = context.requireAttribute(SPAN).openScope()) {
			return call.proceed(prompt, context);
		}
		finally {
			CALLER.remove();
		}
	}

	private String traceToolCall(ToolCallInterceptor.Joinpoint call, String tool, String arguments,
			ExecutionContext context) {
		Observation span = span("agent.tool", "execute_tool", tool, context)
			.lowCardinalityKeyValue("gen_ai.tool.name", tool);
		content(span, "gen_ai.tool.call.arguments", arguments);
		start(span, context);
		try (Scope scope = span.openScope()) {
			String result = call.proceed(tool, arguments, context);
			content(span, "gen_ai.tool.call.result", result);
			return result;
		}
		catch (RuntimeException ex) {
			span.error(ex);
			throw ex;
		}
		finally {
			span.stop();
		}
	}

	private Observation span(String name, String operation, String label, ExecutionContext context) {
		return Observation.createNotStarted(name, this.registry)
			.contextualName(label)
			.lowCardinalityKeyValue("gen_ai.operation.name", operation)
			.highCardinalityKeyValues(runAttributes(context));
	}

	private void start(Observation span, ExecutionContext context) {
		Observation parent = parent(context);
		if (parent == null) {
			span.start();
			return;
		}
		// The tracer goes by the span that is current on this thread
		try (Scope scope = parent.openScope()) {
			span.parentObservation(parent).start();
		}
	}

	private Observation parent(ExecutionContext context) {
		Observation agent = context.getAttribute(SPAN);
		Observation current = this.registry.getCurrentObservation();
		if (current == null || current.isNoop()) {
			return agent;
		}
		// An agent used as a tool belongs to the tool call, and not directly to its caller
		boolean toolCallOfAgent = (current.getContextView().getParentObservation() == agent);
		return (agent == null || toolCallOfAgent ? current : agent);
	}

	/** Groups the traces of a conversation, and those of a customer. */
	private static KeyValues runAttributes(ExecutionContext context) {
		KeyValues attributes = KeyValues.of("gen_ai.conversation.id", context.getRunId().sessionId(), "agent.run.id",
				context.getRunId().runId());
		Ticket ticket = context.getRoot().getStorage().getOrNull(Guardrails.TICKET);
		return (ticket != null ? attributes.and("user.id", ticket.customerId()) : attributes);
	}

	/** Those of the agent that is calling the model on this thread, if any. */
	static KeyValues callerAttributes() {
		ExecutionContext caller = CALLER.get();
		return (caller != null ? runAttributes(caller) : KeyValues.empty());
	}

	private void content(Observation span, String key, Object value) {
		if (this.includeContent) {
			span.highCardinalityKeyValue(key,
					value instanceof String text ? text : JsonMapper.shared().writeValueAsString(value));
		}
	}

	private class AgentSpans implements AgentLifecycleHook {

		@Override
		public void onAgentStart(ExecutionContext context) {
			String path = context.getPath();
			String agent = (path.isEmpty() ? "support-desk" : path.substring(0, path.length() - 1));
			Observation span = span("agent.run", "invoke_agent", agent, context)
				.lowCardinalityKeyValue("gen_ai.agent.name", agent);
			start(span, context);
			context.setAttribute(SPAN, span);
		}

		@Override
		public void onAgentCompletion(Object output, ExecutionContext context) {
			stop(context, output);
		}

		/** Waiting for a person is not an error. The answer starts a new trace in the same session. */
		@Override
		public void onAgentInterruption(InteractionRequiredException interruption, ExecutionContext context) {
			context.requireAttribute(SPAN).lowCardinalityKeyValue("agent.interrupted", "true");
			stop(context, interruption.getPayload());
		}

		@Override
		public void onAgentFailure(RuntimeException error, ExecutionContext context) {
			context.requireAttribute(SPAN).error(error);
			context.requireAttribute(SPAN).stop();
		}

		private void stop(ExecutionContext context, Object output) {
			Observation span = context.requireAttribute(SPAN);
			Object input = context.getInputValue();
			if (context.getParent() == null) {
				// The ticket, and so the customer, is only known once the run has started
				span.highCardinalityKeyValues(runAttributes(context));
				input = context.getStorage().getOrNull(Guardrails.TICKET);
			}
			if (input != null) {
				content(span, "gen_ai.input.messages", input instanceof Ticket ticket ? ticket.message() : input);
			}
			content(span, "gen_ai.output.messages", output);
			span.stop();
		}

	}

}
