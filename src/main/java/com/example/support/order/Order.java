package com.example.support.order;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

public record Order(String id, String customerId, String item, BigDecimal total, Status status,
		@Nullable LocalDate deliveredOn) {

	public enum Status {

		PROCESSING, IN_TRANSIT, DELIVERED

	}

}
