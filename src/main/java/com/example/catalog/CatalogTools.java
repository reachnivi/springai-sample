package com.example.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpTool.McpAnnotations;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/**
 * Like {@code @Tool}, but for agents in other processes. The sample data stands in for the
 * product database.
 */
@Component
public class CatalogTools {

	private static final Logger logger = LoggerFactory.getLogger(CatalogTools.class);

	private final Map<String, Product> products = List
		.of(new Product("KB-7", "Wireless keyboard", new BigDecimal("49.90"), 120, """
				Pairing: hold Fn and B for three seconds until the light flashes blue, then choose "Acme KB-7" on \
				your device. It remembers one device at a time: to change devices, hold Fn and Esc for five \
				seconds first. Battery: two AAA, about six months. A red light means that they are almost empty."""),
				new Product("EM-3", "Espresso machine", new BigDecimal("349.00"), 8, """
						First use: fill the tank and run two cups of water without coffee. Descale every two months: \
						an orange light reminds you. If no water comes out, switch it off, let it cool for \
						20 minutes, and clean the filter basket."""),
				new Product("DL-1", "Desk lamp", new BigDecimal("29.00"), 0, """
						Takes one E14 LED bulb of at most 7 watts. Touch the foot to switch it on, hold it to \
						dim. Expected back in stock in three weeks."""),
				new Product("HP-9", "Headphones", new BigDecimal("199.00"), 34, """
						Pairing: hold the power button for five seconds until you hear a tone. Reset: hold power and \
						volume down for ten seconds. The warranty of the manufacturer lasts two years."""))
		.stream()
		.collect(Collectors.toMap(Product::id, Function.identity()));

	@McpTool(description = "Find products of Acme Store by name. Returns their id, price and stock. Call it first.",
			annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
	public String searchProducts(
			@McpToolParam(description = "One word of the product name, for example keyboard") String name) {
		logger.info("searchProducts({})", name);
		String word = name.toLowerCase(Locale.ROOT).strip();
		String found = this.products.values()
			.stream()
			.filter(product -> product.name().toLowerCase(Locale.ROOT).contains(word))
			.map(product -> "%s: %s, %s, %s".formatted(product.id(), product.name(), product.price(),
					(product.inStock() > 0 ? product.inStock() + " in stock" : "out of stock")))
			.collect(Collectors.joining("\n"));
		return (found.isEmpty() ? "No product matches '" + name + "'" : found);
	}

	@McpTool(description = "The manual of a product: setup, pairing, care, lights, troubleshooting.",
			annotations = @McpAnnotations(readOnlyHint = true, destructiveHint = false, openWorldHint = false))
	public String productManual(
			@McpToolParam(description = "Product id as returned by the search, for example KB-7") String productId) {
		logger.info("productManual({})", productId);
		Product product = this.products.get(productId);
		return (product != null ? product.manual() : "No product has the id '" + productId + "'");
	}

}
