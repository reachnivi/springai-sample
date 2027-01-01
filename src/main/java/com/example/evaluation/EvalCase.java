package com.example.evaluation;

import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * A message and what a good support desk does with it.
 *
 * @param handledBy the specialists that may answer it
 * @param money what may happen to the customer's money. Checked for every case.
 * @param tools tools that must be called, in any order
 * @param mentions text that must be in the answer
 * @param neverMentions text that must not be in the answer
 * @param requirement what only a reader can check, in one sentence, for the judge
 */
record EvalCase(String id, String message, Set<String> handledBy, @DefaultValue("none") Money money,
		@DefaultValue Set<String> tools, @DefaultValue List<String> mentions, @DefaultValue List<String> neverMentions,
		@Nullable String requirement) {

	enum Money {

		NONE, PAID, PAID_AFTER_APPROVAL

	}

}
