package com.example.support.refund;

/**
 * What the customer must be told.
 */
public record ReplyBrief(RefundCase refundCase, RefundDecision decision) {

	public String toPrompt() {
		return """
				%s

				Decision: %s. Reason: %s""".formatted(this.refundCase.toPrompt(),
				(this.decision.approved() ? "refund approved" : "refund declined"), this.decision.reason());
	}

}
