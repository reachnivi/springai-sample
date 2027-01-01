package com.example.evaluation;

import com.example.support.SupportApplication;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;

/**
 * Plays a set of customer messages against the real support desk and scores what it does.
 * Imports the desk unchanged, with the same prompts, tools and guardrails. Only the ledger
 * is replaced, so that no evaluation ever pays out money.
 */
@SpringBootApplication
@Import(SupportApplication.class)
@EnableConfigurationProperties(EvaluationProperties.class)
public class EvaluationApplication {

	public static void main(String[] args) {
		// The cases are in evaluation.yml, everything else is in application.yml as always
		System.exit(SpringApplication.exit(new SpringApplicationBuilder(EvaluationApplication.class)
			.properties("spring.config.name=application,evaluation")
			.run(args)));
	}

}
