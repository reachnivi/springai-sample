package com.example.support.tracing;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationFilter;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.observation.ChatModelObservationContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Spring AI records the model, the settings and the tokens of a model call, but not what
 * was said. This adds the messages, and the conversation the call belongs to.
 */
@Component
public class ModelCallContent implements ObservationFilter {

	private final boolean includeContent;

	public ModelCallContent(@Value("${support.tracing.include-content}") boolean includeContent) {
		this.includeContent = includeContent;
	}

	@Override
	public Observation.Context map(Observation.Context context) {
		if (!(context instanceof ChatModelObservationContext modelCall)) {
			return context;
		}
		AgentTracing.callerAttributes().forEach(context::addHighCardinalityKeyValue);
		if (this.includeContent) {
			add(context, "gen_ai.input.messages", modelCall.getRequest().getInstructions());
			ChatResponse response = modelCall.getResponse();
			if (response != null && response.getResult() != null) {
				add(context, "gen_ai.output.messages", List.of(response.getResult().getOutput()));
			}
		}
		return context;
	}

	private static void add(Observation.Context context, String key, List<? extends Message> messages) {
		String json = JsonMapper.shared().writeValueAsString(messages.stream().map(ModelCallContent::toMap).toList());
		context.addHighCardinalityKeyValue(KeyValue.of(key, json));
	}

	private static Map<String, Object> toMap(Message message) {
		List<Map<String, Object>> parts = new ArrayList<>();
		if (message instanceof ToolResponseMessage toolMessage) {
			toolMessage.getResponses()
				.forEach(response -> parts.add(Map.of("type", "tool_call_response", "id", response.id(), "response",
						response.responseData())));
		}
		else if (message.getText() != null && !message.getText().isEmpty()) {
			parts.add(Map.of("type", "text", "content", message.getText()));
		}
		if (message instanceof AssistantMessage assistantMessage) {
			assistantMessage.getToolCalls()
				.forEach(call -> parts.add(Map.of("type", "tool_call", "id", call.id(), "name", call.name(),
						"arguments", call.arguments())));
		}
		return Map.of("role", message.getMessageType().getValue(), "parts", parts);
	}

}
