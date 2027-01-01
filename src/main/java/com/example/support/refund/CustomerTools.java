package com.example.support.refund;

import com.example.support.order.OrderRepository;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class CustomerTools {

	private final OrderRepository orders;

	private final RefundLedger refunds;

	public CustomerTools(OrderRepository orders, RefundLedger refunds) {
		this.orders = orders;
		this.refunds = refunds;
	}

	@Tool(description = "List all the orders of a customer.")
	public String orderHistory(@ToolParam(description = "Customer number, for example C-1") String customerId) {
		return this.orders.findByCustomer(customerId).toString();
	}

	@Tool(description = "List the refunds a customer got in the past.")
	public String refundHistory(@ToolParam(description = "Customer number, for example C-1") String customerId) {
		return this.refunds.findByCustomer(customerId).toString();
	}

}
