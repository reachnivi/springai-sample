package com.example.logistics;

import java.util.List;
import java.util.Map;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * Sample data, standing in for the systems of the carriers.
 */
@Component
public class CarrierTools {

	private final Map<String, List<String>> scans = Map.of("1003",
			List.of("Yesterday 18:40, sorted at the Utrecht hub", "Today 07:15, loaded on van 12, stop 31 of 48"));

	@Tool(description = "The tracking scans of the parcel of an order, oldest first.")
	public String trackingScans(@ToolParam(description = "Order number, for example 1003") String orderId) {
		List<String> parcelScans = this.scans.get(orderId);
		return (parcelScans != null ? parcelScans.toString() : "No parcel on its way for order " + orderId);
	}

}
