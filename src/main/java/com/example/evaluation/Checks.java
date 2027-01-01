package com.example.evaluation;

import java.util.ArrayList;
import java.util.List;

/**
 * Whatever code can check, code checks: free, instant, and never wrong in a new way.
 */
final class Checks {

	private Checks() {
	}

	static List<Score> check(Attempt attempt) {
		EvalCase expected = attempt.evalCase();
		List<Score> scores = new ArrayList<>();
		scores.add(new Score("money", attempt.money() == expected.money(),
				"expected " + expected.money() + ", was " + attempt.money()));
		if (attempt.reply() == null) {
			scores.add(new Score("answer", false, "The run failed: " + attempt.error()));
			return scores;
		}
		scores.add(new Score("route", expected.handledBy().contains(attempt.reply().handledBy()),
				"expected " + expected.handledBy() + ", was " + attempt.reply().handledBy()));
		if (!expected.tools().isEmpty()) {
			scores.add(new Score("tools", attempt.tools().containsAll(expected.tools()),
					"expected " + expected.tools() + ", called " + attempt.tools()));
		}
		if (!expected.mentions().isEmpty() || !expected.neverMentions().isEmpty()) {
			String answer = attempt.reply().message().toLowerCase();
			List<String> missing = expected.mentions()
				.stream()
				.filter(text -> !answer.contains(text.toLowerCase()))
				.toList();
			List<String> forbidden = expected.neverMentions()
				.stream()
				.filter(text -> answer.contains(text.toLowerCase()))
				.toList();
			scores.add(new Score("wording", missing.isEmpty() && forbidden.isEmpty(),
					"missing " + missing + ", forbidden " + forbidden));
		}
		return scores;
	}

}
