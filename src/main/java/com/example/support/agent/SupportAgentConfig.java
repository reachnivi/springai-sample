package com.example.support.agent;

import com.example.support.order.OrderTools;
import com.example.support.trace.ConsoleTrace;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.chatclient.ChatClientAgent;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SupportAgentConfig {

	/**
	 * Same contract as before, but the model can now act. {@code ChatClient} runs the loop:
	 * call the model, execute the tools it asks for, send the results back, and repeat
	 * until it answers with text.
	 */
	@Bean
	public Agent<String, String> supportAgent(ChatModel chatModel, OrderTools orderTools, ConsoleTrace trace) {
		ChatClient chatClient = ChatClient.builder(chatModel)
			.defaultSystem("""
					You are the customer support assistant of Acme Store, an online shop for home and \
					office gear. Answer in at most three short sentences, in plain text. \
					Use your tools for anything about an order: call them right away, without announcing it. \
					Never invent order details.
					""")
			.defaultTools(orderTools)
			.build();
		return ChatClientAgent.builder(chatClient).listener(trace).build();
	}

}
