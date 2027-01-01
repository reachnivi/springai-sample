package com.example.support.refund;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

@JsonPropertyOrder({ "feedback", "accepted" })
public record Critique(@JsonPropertyDescription("Whether the reply can be sent as it is") boolean accepted,
		@JsonPropertyDescription("What to change, or an empty string if accepted") String feedback) {
}
