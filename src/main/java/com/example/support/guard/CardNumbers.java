package com.example.support.guard;

import java.util.regex.Pattern;

public final class CardNumbers {

	private static final Pattern CANDIDATE = Pattern.compile("\\b\\d(?:[ -]?\\d){12,18}\\b");

	private CardNumbers() {
	}

	/**
	 * Replace payment card numbers, and leave other long numbers alone.
	 */
	public static String redact(String text) {
		return CANDIDATE.matcher(text)
			.replaceAll(match -> passesLuhnCheck(match.group().replaceAll("\\D", "")) ? "[card number removed]"
					: match.group());
	}

	private static boolean passesLuhnCheck(String digits) {
		int sum = 0;
		for (int i = 0; i < digits.length(); i++) {
			int digit = digits.charAt(digits.length() - 1 - i) - '0';
			int value = (i % 2 == 0 ? digit : digit * 2);
			sum += (value > 9 ? value - 9 : value);
		}
		return sum % 10 == 0;
	}

}
