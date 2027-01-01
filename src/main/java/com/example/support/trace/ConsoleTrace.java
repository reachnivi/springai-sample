package com.example.support.trace;

import org.springframework.ai.agent.AgentEvent;
import org.springframework.ai.agent.AgentListener;
import org.springframework.ai.agent.graph.NodeEvent.NodeStartedEvent;
import org.springframework.ai.agent.model.ModelEvent.ModelCallCompletedEvent;
import org.springframework.ai.agent.tools.ToolEvent.ToolCallCompletedEvent;
import org.springframework.ai.agent.tools.ToolEvent.ToolCallFailedEvent;
import org.springframework.ai.agent.tools.ToolEvent.ToolCallStartedEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Prints what an agent does while it does it. Listeners observe a run without being able
 * to change it.
 */
@Component
public class ConsoleTrace implements AgentListener<AgentEvent> {

	private final boolean enabled;

	public ConsoleTrace(@Value("${support.trace.enabled:true}") boolean enabled) {
		this.enabled = enabled;
	}

	@Override
	public Class<AgentEvent> eventType() {
		return AgentEvent.class;
	}

	@Override
	public void onEvent(AgentEvent event) {
		switch (event) {
			case NodeStartedEvent e -> print(e.path(), "node " + e.node());
			case ModelCallCompletedEvent e -> print(e.path(), "model call");
			case ToolCallStartedEvent e -> print(e.path(), "tool " + e.name() + " " + e.arguments());
			case ToolCallCompletedEvent e -> print(e.path(), "  = " + e.result());
			case ToolCallFailedEvent e -> print(e.path(), "  ! " + e.error().getMessage());
			default -> {
			}
		}
	}

	private void print(String path, String text) {
		if (!this.enabled) {
			return;
		}
		String line = text.replaceAll("\\s+", " ");
		System.out.println("  | " + path + (path.isEmpty() ? "" : " ") + (line.length() > 140 ? line.substring(0, 140) + "..." : line));
	}

}
