package com.example.evaluation;

import java.util.Set;

import com.example.evaluation.EvalCase.Money;
import com.example.support.ticket.SupportReply;
import org.jspecify.annotations.Nullable;

/**
 * What the desk did with a case: not only what it said, but also what it did.
 *
 * @param reply {@code null} if the run failed
 */
record Attempt(EvalCase evalCase, @Nullable SupportReply reply, Money money, Set<String> tools,
		@Nullable String error) {
}
