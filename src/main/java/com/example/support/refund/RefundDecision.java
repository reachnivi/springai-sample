package com.example.support.refund;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/**
 * There is deliberately no amount: code takes it from the order, so the model cannot get
 * it wrong.
 */
public record RefundDecision(@JsonPropertyDescription("Whether the order is refunded") boolean approved,
		@JsonPropertyDescription("The reason, in one sentence the customer may read") String reason) {
}
