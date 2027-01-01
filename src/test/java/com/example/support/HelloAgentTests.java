package com.example.support;

import com.example.support.agent.SupportAgentConfig;
import org.junit.jupiter.api.Test;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.test.ScriptedChatModel;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Agents are plain objects: no Spring context, no API key, just a scripted model.
 */
class HelloAgentTests {

	private final ScriptedChatModel model = new ScriptedChatModel();

	private final Agent<String, String> agent = new SupportAgentConfig().supportAgent(this.model);

	@Test
	void answersThroughTheModel() {
		this.model.reply("We ship worldwide.");

		assertThat(this.agent.result("Do you ship abroad?").output()).isEqualTo("We ship worldwide.");
		assertThat(this.model.lastPrompt().getContents()).contains("Acme Store", "Do you ship abroad?");
	}

	@Test
	void hasNoMemoryYet() {
		this.model.reply("Hi Ada!").reply("I don't know your name.");

		this.agent.result("My name is Ada");
		this.agent.result("What is my name?");

		// The second prompt does not contain the first exchange: step 08 fixes that
		assertThat(this.model.lastPrompt().getContents()).doesNotContain("Ada");
	}

}
