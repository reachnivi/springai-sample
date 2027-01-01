package com.example.support.supervisor;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.example.support.order.OrderTools;
import com.example.support.refund.CustomerTools;
import org.jspecify.annotations.Nullable;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.AttributeAccessor;
import org.springframework.ai.agent.chatclient.ChatClientAgent;
import org.springframework.ai.agent.tools.AgentTools;
import org.springframework.ai.agent.tools.AttributeAwareToolCallback;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.util.json.schema.JsonSchemaGenerator;
import org.springframework.beans.factory.ObjectProvider;

import tools.jackson.databind.json.JsonMapper;

/**
 * Creates an agent while the run is going on. The model writes its instructions and picks
 * its tools. Code decides which tools there are to pick from.
 */
class HelperTool implements AttributeAwareToolCallback {

	private static final String BRIEFING = """
			You help the support team of Acme Store with one task, and then your job is over. \
			Use your tools, and never invent facts. Report what you found out to your team lead in a few short \
			sentences, with all numbers and dates. Say so if you could not find something out.
			Your role: %s""";

	private final ChatModel chatModel;

	/** Tools that only read. Nothing here moves money, and nothing here can hire helpers. */
	private final List<ToolCallback> localTools;

	private final ObjectProvider<SyncMcpToolCallbackProvider> catalog;

	HelperTool(ChatModel chatModel, OrderTools orderTools, CustomerTools customerTools,
			ToolCallbackProvider supportSkills, ObjectProvider<SyncMcpToolCallbackProvider> catalog) {
		this.chatModel = chatModel;
		this.localTools = Stream
			.concat(Arrays.stream(ToolCallbacks.from(orderTools, customerTools)),
					Arrays.stream(supportSkills.getToolCallbacks()))
			.toList();
		this.catalog = catalog;
	}

	@Override
	public ToolDefinition getToolDefinition() {
		return ToolDefinition.builder()
			.name("hireHelper")
			.description("""
					Hire a temporary helper for one part of the message that no specialist covers, or that needs tools \
					of more than one of them. It knows only what you tell it. Available tools: \
					""" + String.join(", ", availableTools().keySet()))
			.inputSchema(JsonSchemaGenerator.generateForType(Assignment.class))
			.build();
	}

	@Override
	public String call(String input, @Nullable ToolContext toolContext, AttributeAccessor attributes) {
		Assignment assignment = JsonMapper.shared().readValue(input, Assignment.class);
		Map<String, ToolCallback> available = availableTools();
		List<String> unknown = assignment.tools().stream().filter(tool -> !available.containsKey(tool)).toList();
		if (!unknown.isEmpty()) {
			return "There are no tools " + unknown + ". Choose from " + available.keySet();
		}
		ChatClient chatClient = ChatClient.builder(this.chatModel)
			.defaultSystem(BRIEFING.formatted(assignment.role()))
			.defaultToolCallbacks(assignment.tools().stream().distinct().map(available::get).toList())
			.build();
		Agent<String, String> helper = ChatClientAgent.builder(chatClient)
			.name("helper")
			.description(assignment.role())
			.build();
		// From here on an agent like any other, nested in this run: guardrails, metrics and
		// traces cover it
		String task = JsonMapper.shared().writeValueAsString(Map.of(AgentTools.DEFAULT_INPUT_PROPERTY, assignment.task()));
		return ((AttributeAwareToolCallback) AgentTools.asToolCallback(helper)).call(task, toolContext, attributes);
	}

	/** Asked each time, because the catalog can come and go. */
	private Map<String, ToolCallback> availableTools() {
		Map<String, ToolCallback> tools = new LinkedHashMap<>();
		Stream
			.concat(this.localTools.stream(),
					this.catalog.stream().flatMap(provider -> Arrays.stream(provider.getToolCallbacks())))
			.forEach(tool -> tools.put(tool.getToolDefinition().name(), tool));
		return tools;
	}

	record Assignment(@ToolParam(description = "Who the helper is, and how to go about the task") String role,
			@ToolParam(description = "The task, with every detail it needs, like customer and order numbers") String task,
			@ToolParam(description = "Tools it needs, as few as possible. Only names from the list of available "
					+ "tools") List<String> tools) {
	}

}
