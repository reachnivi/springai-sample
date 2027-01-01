package com.example.support.refund;

import java.math.BigDecimal;

/**
 * What the agents suggest. The amount comes from the order, not from a model.
 */
public record RefundProposal(String orderId, String item, BigDecimal amount, RefundDecision decision) {
}
