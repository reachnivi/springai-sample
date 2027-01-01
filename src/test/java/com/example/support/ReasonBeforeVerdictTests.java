package com.example.support;

import com.example.support.refund.Critique;
import com.example.support.refund.Opinion;
import com.example.support.refund.RefundDecision;
import org.junit.jupiter.api.Test;

import org.springframework.ai.converter.BeanOutputConverter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Models must write their reasons before their verdict, see {@link Opinion}.
 */
class ReasonBeforeVerdictTests {

	@Test
	void schemasAskForTheReasonFirst() {
		assertThat(schema(Opinion.class)).containsSubsequence("\"rationale\" : {", "\"inFavour\" : {");
		assertThat(schema(RefundDecision.class)).containsSubsequence("\"reason\" : {", "\"approved\" : {");
		assertThat(schema(Critique.class)).containsSubsequence("\"feedback\" : {", "\"accepted\" : {");
	}

	private static String schema(Class<?> type) {
		return new BeanOutputConverter<>(type).getJsonSchema();
	}

}
