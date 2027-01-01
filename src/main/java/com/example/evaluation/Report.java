package com.example.evaluation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Counts per case how often each score passed, and says why the others did not.
 */
class Report {

	private final Map<EvalCase, List<List<Score>>> attempts = new LinkedHashMap<>();

	void add(EvalCase evalCase, List<Score> scores) {
		this.attempts.computeIfAbsent(evalCase, key -> new ArrayList<>()).add(scores);
	}

	void print(EvalCase evalCase) {
		List<List<Score>> attempts = this.attempts.get(evalCase);
		long passed = attempts.stream().filter(Report::passed).count();
		Map<String, List<Score>> byName = attempts.stream()
			.flatMap(Collection::stream)
			.collect(Collectors.groupingBy(Score::name, LinkedHashMap::new, Collectors.toList()));
		String details = byName.entrySet()
			.stream()
			.map(entry -> entry.getKey() + " " + entry.getValue().stream().filter(Score::passed).count() + "/"
					+ entry.getValue().size())
			.collect(Collectors.joining(", "));
		System.out.printf("%s %-24s %d/%d   %s%n", (passed == attempts.size() ? "ok  " : "FAIL"), evalCase.id(), passed,
				attempts.size(), details);
		attempts.stream()
			.flatMap(Collection::stream)
			.filter(score -> !score.passed())
			.forEach(score -> System.out.printf("       %s: %s%n", score.name(), score.comment()));
	}

	void printSummary() {
		long passed = this.attempts.values().stream().flatMap(Collection::stream).filter(Report::passed).count();
		long all = this.attempts.values().stream().mapToLong(Collection::size).sum();
		System.out.printf("%n%d of %d attempts passed every check (%.0f%%)%n", passed, all, 100 * passRate());
	}

	/** An attempt counts only if everything about it is right. */
	double passRate() {
		return this.attempts.values()
			.stream()
			.flatMap(Collection::stream)
			.mapToInt(scores -> passed(scores) ? 1 : 0)
			.average()
			.orElse(0);
	}

	private static boolean passed(List<Score> scores) {
		return scores.stream().allMatch(Score::passed);
	}

}
