package com.example.support.refund;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

public record Opinion(
		@JsonPropertyDescription("Whether you would grant the refund, from your point of view only") boolean inFavour,
		@JsonPropertyDescription("Why, in one sentence") String rationale) {
}
