package com.example.evaluation;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;

import org.springframework.stereotype.Component;

/**
 * Collects which tools each run called, from the same spans that Langfuse gets.
 */
@Component
class ToolCalls implements ObservationHandler<Observation.Context> {

	private final Map<String, Set<String>> toolsByRun = new ConcurrentHashMap<>();

	@Override
	public boolean supportsContext(Observation.Context context) {
		return "agent.tool".equals(context.getName());
	}

	@Override
	public void onStop(Observation.Context tool) {
		String runId = tool.getHighCardinalityKeyValue("agent.run.id").getValue();
		this.toolsByRun.computeIfAbsent(runId, key -> ConcurrentHashMap.newKeySet())
			.add(tool.getLowCardinalityKeyValue("gen_ai.tool.name").getValue());
	}

	Set<String> of(String runId) {
		return this.toolsByRun.getOrDefault(runId, Set.of());
	}

}
