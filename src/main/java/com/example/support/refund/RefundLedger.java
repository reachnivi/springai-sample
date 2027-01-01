package com.example.support.refund;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.example.support.order.Order;

import org.springframework.stereotype.Repository;

/**
 * Sample data, standing in for your payment system.
 */
@Repository
public class RefundLedger {

	private final Map<String, Refund> refunds = new ConcurrentHashMap<>(
			Map.of("sample", new Refund("0907", "C-1", new BigDecimal("15.00"), LocalDate.now().minusMonths(14))));

	public List<Refund> findByCustomer(String customerId) {
		return this.refunds.values().stream().filter(refund -> refund.customerId().equals(customerId)).toList();
	}

	/**
	 * Pay back an order. Calling this again with the same key has no effect: a run that
	 * crashes right after paying executes the step again when it resumes.
	 */
	public void issue(String idempotencyKey, Order order) {
		this.refunds.putIfAbsent(idempotencyKey,
				new Refund(order.id(), order.customerId(), order.total(), LocalDate.now()));
	}

	public record Refund(String orderId, String customerId, BigDecimal amount, LocalDate issuedOn) {
	}

}
