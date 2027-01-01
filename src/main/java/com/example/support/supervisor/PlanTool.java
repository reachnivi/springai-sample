package com.example.support.supervisor;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * A tool that does nothing but make the model think in steps. It writes the plan down, and
 * the answer reminds it of what is left. Its messages are where the plan is stored.
 */
@Component
class PlanTool {

	@Tool(description = """
			Write down your plan for a message with three or more parts, before you do anything else. \
			Call it again with the whole plan whenever a step is done.""")
	String updatePlan(@ToolParam(description = "All the steps, in order") List<Step> steps) {
		List<String> open = steps.stream().filter(step -> !step.done()).map(Step::task).toList();
		if (open.isEmpty()) {
			return "Everything is done. Write the answer to the customer now.";
		}
		return open.stream().collect(Collectors.joining("\n- ", "Still to do:\n- ", "\nGo on with the first one."));
	}

	record Step(@ToolParam(description = "What to find out, in a few words") String task, boolean done) {
	}

}
