package com.example.support;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;

/**
 * Runs the real application wiring against a scripted model: no API key, no terminal.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(properties = { "support.cli.enabled=false", "spring.ai.model.chat=none",
		"support.checkpoints.dir=target/checkpoints", "support.notes.dir=target/notes" })
@Import(SupportTest.ScriptedModelConfig.class)
@DirtiesContext(classMode = ClassMode.BEFORE_EACH_TEST_METHOD) // a fresh script each time
@interface SupportTest {

	@TestConfiguration
	class ScriptedModelConfig {

		@Bean
		ScriptedChatModel chatModel() {
			return new ScriptedChatModel();
		}

	}

}
