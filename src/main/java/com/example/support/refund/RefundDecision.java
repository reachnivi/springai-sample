package com.example.support.refund;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

/**
 * There is deliberately no amount: code takes it from the order, so the model cannot get
 * it wrong.
 */
@JsonPropertyOrder({ "reason", "approved" })
public record RefundDecision(@JsonPropertyDescription("Whether the order is refunded") boolean approved,
		@JsonPropertyDescription("The reason, in one sentence the customer may read") String reason) {
}
