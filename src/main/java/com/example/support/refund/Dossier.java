package com.example.support.refund;

/**
 * Everything needed to decide.
 */
public record Dossier(RefundCase refundCase, Assessment assessment) {

	public String toPrompt() {
		return """
				%s

				Policy analyst: %s
				Risk analyst: %s
				Loyalty analyst: %s""".formatted(this.refundCase.toPrompt(), this.assessment.policy(),
				this.assessment.risk(), this.assessment.loyalty());
	}

}
