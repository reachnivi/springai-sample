package com.example.support;

import org.junit.jupiter.api.Test;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = { "support.cli.enabled=false", "spring.ai.model.chat=none" })
class ApplicationContextTests {

	@Autowired
	private Agent<?, ?> supportAgent;

	@Test
	void wiresTheAgent() {
		assertThat(this.supportAgent).isNotNull();
	}

	@TestConfiguration
	static class ScriptedModelConfig {

		@Bean
		ScriptedChatModel chatModel() {
			return new ScriptedChatModel();
		}

	}

}
