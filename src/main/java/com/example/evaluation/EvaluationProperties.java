package com.example.evaluation;

import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param name what this evaluation is called in the report and in Langfuse
 * @param repetitions how often each case is played. Models do not answer the same way twice.
 * @param only the ids of the cases to play, all of them if empty
 * @param judgeModel the model that judges, by default the one that runs the desk
 * @param requiredPassRate below this, the application ends with an error, for your build
 */
@ConfigurationProperties("evaluation")
record EvaluationProperties(String name, @DefaultValue("1") int repetitions, @DefaultValue Set<String> only,
		@Nullable String judgeModel, @DefaultValue("0") double requiredPassRate, List<EvalCase> cases) {

	List<EvalCase> selectedCases() {
		return this.cases.stream().filter(it -> this.only.isEmpty() || this.only.contains(it.id())).toList();
	}

}
