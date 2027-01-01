package com.example.logistics;

public record ParcelQuestion(String orderId, String question) {

	String toPrompt() {
		return "About the parcel of order %s: %s".formatted(this.orderId, this.question);
	}

}
