package com.example.support.order;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.example.support.order.Order.Status;

import org.springframework.stereotype.Repository;

/**
 * Sample data, standing in for your database. Dates are relative to today.
 */
@Repository
public class OrderRepository {

	private final List<Order> orders = List.of(
			new Order("1001", "C-1", "Wireless keyboard", new BigDecimal("49.90"), Status.DELIVERED, daysAgo(3)),
			new Order("1002", "C-1", "Espresso machine", new BigDecimal("349.00"), Status.DELIVERED, daysAgo(6)),
			new Order("1003", "C-1", "Desk lamp", new BigDecimal("29.00"), Status.IN_TRANSIT, null),
			new Order("1004", "C-1", "Headphones", new BigDecimal("199.00"), Status.DELIVERED, daysAgo(95)),
			new Order("2001", "C-2", "Standing desk", new BigDecimal("599.00"), Status.PROCESSING, null));

	public Optional<Order> findById(String orderId) {
		return this.orders.stream().filter(order -> order.id().equals(orderId)).findFirst();
	}

	public List<Order> findByCustomer(String customerId) {
		return this.orders.stream().filter(order -> order.customerId().equals(customerId)).toList();
	}

	private static LocalDate daysAgo(int days) {
		return LocalDate.now().minusDays(days);
	}

}
