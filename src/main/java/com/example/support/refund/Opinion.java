package com.example.support.refund;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

/**
 * The order matters: models write from left to right. With the verdict first, they decide
 * at once and then justify it. With the rationale first, they think before they decide.
 */
@JsonPropertyOrder({ "rationale", "inFavour" })
public record Opinion(
		@JsonPropertyDescription("Whether you would grant the refund, from your point of view only") boolean inFavour,
		@JsonPropertyDescription("Why, in one sentence") String rationale) {
}
