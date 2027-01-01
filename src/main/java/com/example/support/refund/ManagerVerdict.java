package com.example.support.refund;

/**
 * The answer of a person to a {@link RefundProposal}.
 *
 * @param reason what to tell the customer if the refund is rejected
 */
public record ManagerVerdict(boolean approved, String reason) {

	public static ManagerVerdict approve() {
		return new ManagerVerdict(true, "");
	}

	public static ManagerVerdict reject(String reason) {
		return new ManagerVerdict(false, reason);
	}

}
