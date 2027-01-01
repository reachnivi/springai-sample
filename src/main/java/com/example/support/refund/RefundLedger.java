package com.example.support.refund;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Repository;

/**
 * Sample data, standing in for your payment system.
 */
@Repository
public class RefundLedger {

	private final List<Refund> refunds = List
		.of(new Refund("0907", "C-1", new BigDecimal("15.00"), LocalDate.now().minusMonths(14)));

	public List<Refund> findByCustomer(String customerId) {
		return this.refunds.stream().filter(refund -> refund.customerId().equals(customerId)).toList();
	}

	public record Refund(String orderId, String customerId, BigDecimal amount, LocalDate issuedOn) {
	}

}
