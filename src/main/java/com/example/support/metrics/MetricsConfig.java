package com.example.support.metrics;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MetricsConfig {

	/** In memory. Spring Boot Actuator replaces it with one that exports the metrics. */
	@Bean
	@ConditionalOnMissingBean
	public MeterRegistry meterRegistry() {
		return new SimpleMeterRegistry();
	}

}
