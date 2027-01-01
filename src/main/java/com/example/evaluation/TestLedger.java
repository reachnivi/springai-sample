package com.example.evaluation;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.example.support.order.Order;
import com.example.support.refund.RefundLedger;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Repository;

/**
 * Notes which runs wanted to pay, and pays nothing. The refund history stays the same for
 * every case too: the risk analyst would otherwise see the refunds of earlier cases.
 */
@Primary
@Repository
class TestLedger extends RefundLedger {

	private final Set<String> runs = ConcurrentHashMap.newKeySet();

	@Override
	public void issue(String idempotencyKey, Order order) {
		this.runs.add(idempotencyKey);
	}

	boolean wasPaidBy(String runId) {
		return this.runs.contains(runId);
	}

}
