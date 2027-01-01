package com.example.logistics;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;

/**
 * The logistics team's application. It shares no code with {@code com.example.support} and
 * only lives in the same repository to keep the sample simple.
 */
@SpringBootApplication
public class LogisticsApplication {

	public static void main(String[] args) {
		// Settings are in logistics.yml
		new SpringApplicationBuilder(LogisticsApplication.class).properties("spring.config.name=logistics").run(args);
	}

}
