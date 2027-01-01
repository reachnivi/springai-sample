package com.example.support.ticket;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import org.jspecify.annotations.Nullable;

/**
 * What the model must return. Names, enum constants and descriptions all end up in the
 * JSON schema sent with the prompt, so this record is both a type and an instruction.
 */
public record Triage(
		@JsonPropertyDescription("What the customer needs. MIXED if the message makes several different requests") Category category,
		@JsonPropertyDescription("How the customer sounds") Sentiment sentiment,
		@JsonPropertyDescription("The order number mentioned, for example 1001, or null") @Nullable String orderId,
		@JsonPropertyDescription("The request in one neutral sentence") String summary) {

	public enum Category {

		/** Status, delivery or content of an order. */
		ORDER,

		/** Money back, return, or damaged goods. */
		REFUND,

		/** Setting up, using or repairing a product. */
		TECHNICAL,

		/** Several requests of different kinds in one message. */
		MIXED,

		/** Anything else. */
		GENERAL

	}

	public enum Sentiment {

		POSITIVE, NEUTRAL, NEGATIVE

	}

}
