package com.example.support.catalog;

import java.util.Set;

import org.springframework.ai.mcp.modern.client.McpModernToolFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The connection itself is configured in application.yml, under {@code spring.ai.mcp}.
 */
@Configuration
public class CatalogClientConfig {

	/** The tools we have looked at. */
	private static final Set<String> ALLOWED = Set.of("searchProducts", "productManual");

	/**
	 * An MCP server decides which tools it offers, and describes them in words that end up
	 * in the prompt. So a tool that it adds later does not reach our agents by itself.
	 */
	@Bean
	public McpModernToolFilter allowedTools() {
		return (connection, tool) -> ALLOWED.contains(tool.name());
	}

}
