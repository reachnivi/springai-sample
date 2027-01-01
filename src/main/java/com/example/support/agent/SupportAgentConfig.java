package com.example.support.agent;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.chatclient.ChatClientAgent;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SupportAgentConfig {

	/**
	 * The smallest useful agent: a {@link ChatClient} (model + system prompt) behind the
	 * typed {@code Agent<I, O>} contract. Callers see "String in, String out"; they do not
	 * know, or care, that there is a model behind it.
	 */
	@Bean
	public Agent<String, String> supportAgent(ChatModel chatModel) {
		ChatClient chatClient = ChatClient.builder(chatModel)
			.defaultSystem("""
					You are the customer support assistant of Acme Store, an online shop for home and \
					office gear. Answer in at most three short sentences, in plain text. \
					If you do not know something, say so: never invent order details.
					""")
			.build();
		return ChatClientAgent.of(chatClient);
	}

}
