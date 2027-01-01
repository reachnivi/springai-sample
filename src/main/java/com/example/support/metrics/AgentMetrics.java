package com.example.support.metrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

import org.springframework.ai.agent.ExecutionContext;
import org.springframework.ai.agent.ExecutionPipeline;
import org.springframework.ai.agent.Feature;
import org.springframework.ai.agent.model.ModelCallInterceptor;
import org.springframework.ai.agent.tools.ToolCallInterceptor;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Component;

/**
 * Which agent takes the time and the tokens? Recorded with Micrometer, so that any
 * monitoring system it supports can show them.
 */
@Component
public class AgentMetrics implements Feature {

	public static final String MODEL_CALLS = "agent.model.calls";

	public static final String MODEL_TOKENS = "agent.model.tokens";

	public static final String TOOL_CALLS = "agent.tool.calls";

	private final MeterRegistry registry;

	public AgentMetrics(MeterRegistry registry) {
		this.registry = registry;
	}

	@Override
	public void install(ExecutionPipeline.Builder pipeline) {
		pipeline.installInterceptor((ModelCallInterceptor) this::measureModelCall);
		pipeline.installInterceptor((ToolCallInterceptor) this::measureToolCall);
	}

	private ChatResponse measureModelCall(ModelCallInterceptor.Joinpoint call, Prompt prompt,
			ExecutionContext context) {
		String agent = agent(context);
		Timer.Sample sample = Timer.start(this.registry);
		try {
			ChatResponse response = call.proceed(prompt, context);
			Usage usage = response.getMetadata().getUsage();
			this.registry.counter(MODEL_TOKENS, "agent", agent).increment(usage.getTotalTokens());
			return response;
		}
		finally {
			sample.stop(this.registry.timer(MODEL_CALLS, "agent", agent));
		}
	}

	private String measureToolCall(ToolCallInterceptor.Joinpoint call, String tool, String arguments,
			ExecutionContext context) {
		return this.registry.timer(TOOL_CALLS, "agent", agent(context), "tool", tool)
			.record(() -> call.proceed(tool, arguments, context));
	}

	/** The path of the agent in the run, for example {@code refunds/reply/review}. */
	private static String agent(ExecutionContext context) {
		String path = context.getPath();
		return (path.isEmpty() ? "support-desk" : path.substring(0, path.length() - 1));
	}

}
