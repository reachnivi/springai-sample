package com.example.support.order;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * What the model may do with orders. The descriptions are part of the prompt: they are how
 * the model decides which tool to call, and with what.
 */
@Component
public class OrderTools {

	private final OrderRepository orders;

	public OrderTools(OrderRepository orders) {
		this.orders = orders;
	}

	@Tool(description = "Look up an order by its number: item, price, status and delivery date.")
	public String findOrder(@ToolParam(description = "Order number, for example 1001") String orderId) {
		// Returned rather than thrown, so that the model can tell the customer or try again
		return this.orders.findById(orderId).map(Order::toString).orElse("There is no order " + orderId);
	}

	@Tool(description = "Estimate the delivery of an order that has not arrived yet.")
	public String estimateDelivery(@ToolParam(description = "Order number, for example 1001") String orderId) {
		return this.orders.findById(orderId).map(order -> switch (order.status()) {
			case PROCESSING -> "Ships within 2 days, then 3 to 5 days of transit";
			case IN_TRANSIT -> "With the carrier, expected within 2 days";
			case DELIVERED -> "Already delivered on " + order.deliveredOn();
		}).orElse("There is no order " + orderId);
	}

}
