package com.example.support.ticket;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import org.jspecify.annotations.Nullable;

/**
 * What the model must return. Names, enum constants and descriptions all end up in the
 * JSON schema sent with the prompt, so this record is both a type and an instruction.
 */
public record Triage(
		@JsonPropertyDescription(Category.MEANING) Category category,
		@JsonPropertyDescription("How the customer sounds") Sentiment sentiment,
		@JsonPropertyDescription("The order number mentioned, for example 1001, or null") @Nullable String orderId,
		@JsonPropertyDescription("The request in one neutral sentence") String summary) {

	public enum Category {

		ORDER, REFUND, TECHNICAL, MIXED, GENERAL;

		/** For the model: it sees the description, but not our comments. */
		static final String MEANING = """
				What the customer wants.
				ORDER: to know the status, delivery or content of an order.
				REFUND: money back or to return something, whatever the reason, even if the product is broken.
				TECHNICAL: help to set up, use or repair a product, or its warranty, without asking for money back. \
				Always this one if something is dangerous: smoke, sparks, a burning smell.
				MIXED: two or more of these in one message.
				GENERAL: anything else.""";

	}

	public enum Sentiment {

		POSITIVE, NEUTRAL, NEGATIVE

	}

}
