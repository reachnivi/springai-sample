package com.example.support.refund;

/**
 * @param number 1 for the first draft, and one more for each revision
 */
public record Draft(int number, ReplyBrief brief, String text) {

	public String toPrompt() {
		return """
				What the customer must be told:
				%s

				Draft to review:
				%s""".formatted(this.brief.toPrompt(), this.text);
	}

}
