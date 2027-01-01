package com.example.catalog;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;

/**
 * The product team's application: an MCP server. It has no agent and no model, only data
 * that any agent can use, this support desk as well as the one in your IDE.
 */
@SpringBootApplication
public class CatalogApplication {

	public static void main(String[] args) {
		// Settings are in catalog.yml
		new SpringApplicationBuilder(CatalogApplication.class).properties("spring.config.name=catalog").run(args);
	}

}
