package com.example.support.logistics;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * Our side of the contract with the logistics team. They have a class of their own: what
 * is shared is the JSON, not the code.
 * <p>
 * The order number is a field of its own, rather than part of the question, so that the
 * guardrails can check it before anything leaves this process.
 */
public record ParcelQuery(@JsonPropertyDescription("Order number, for example 1003") String orderId,
		@JsonPropertyDescription("What you want to know about the parcel") String question) {
}
