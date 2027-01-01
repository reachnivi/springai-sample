package com.example.support.logistics;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.ai.agent.AttributeAccessor;
import org.springframework.ai.agent.InteractionRequiredException;
import org.springframework.ai.agent.tools.AttributeAwareToolCallback;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.definition.ToolDefinition;

/**
 * A remote agent can be down, slow or broken. Telling the model so lets it answer with what
 * it has, where an exception would fail the whole request of the customer.
 */
class OptionalRemoteTool implements AttributeAwareToolCallback {

	private static final Logger logger = LoggerFactory.getLogger(OptionalRemoteTool.class);

	private final AttributeAwareToolCallback delegate;

	OptionalRemoteTool(AttributeAwareToolCallback delegate) {
		this.delegate = delegate;
	}

	@Override
	public ToolDefinition getToolDefinition() {
		return this.delegate.getToolDefinition();
	}

	@Override
	public String call(String toolInput, @Nullable ToolContext toolContext, AttributeAccessor attributes) {
		try {
			return this.delegate.call(toolInput, toolContext, attributes);
		}
		catch (InteractionRequiredException ex) {
			throw ex; // a question for a person, not a failure
		}
		catch (RuntimeException ex) {
			String name = getToolDefinition().name();
			logger.warn("Remote agent '{}' failed, continuing without it: {}", name, ex.getMessage());
			return "The '%s' agent is not available at the moment. Answer without it.".formatted(name);
		}
	}

}
