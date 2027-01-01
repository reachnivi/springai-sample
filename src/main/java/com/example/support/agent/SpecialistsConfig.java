package com.example.support.agent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import com.example.support.order.OrderTools;
import com.example.support.ticket.Ticket;
import com.example.support.ticket.Triage;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.chatclient.ChatClientAgent;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

/**
 * The individual agents. Each has one job, a short prompt, and only the tools it needs.
 */
@Configuration
public class SpecialistsConfig {

	private static final String STYLE = """


			You write on behalf of Acme Store, an online shop for home and office gear. \
			Answer in at most three short sentences, in plain text. Never invent facts.""";

	@Bean
	public Agent<Ticket, Triage> triageAgent(ChatModel chatModel) {
		ChatClient chatClient = ChatClient.builder(chatModel)
			.defaultSystem("You triage incoming messages for the support desk of Acme Store. Do not answer them.")
			.build();
		return ChatClientAgent.builder(chatClient)
			.inputType(Ticket.class, Ticket::message)
			.outputType(Triage.class)
			.build();
	}

	@Bean
	public Agent<String, String> ordersAgent(ChatModel chatModel, OrderTools orderTools) {
		return specialist(chatModel, "You answer questions about orders. Look them up with your tools right away, without announcing it." + STYLE,
				orderTools);
	}

	@Bean
	public Agent<String, String> refundsAgent(ChatModel chatModel, OrderTools orderTools,
			@Value("classpath:refund-policy.md") Resource policy) throws IOException {
		return specialist(chatModel, """
				You tell customers whether an order can be refunded. \
				Look it up with your tools right away, without announcing it, then apply this policy:

				""" + policy.getContentAsString(StandardCharsets.UTF_8) + STYLE, orderTools);
	}

	@Bean
	public Agent<String, String> technicalAgent(ChatModel chatModel) {
		return specialist(chatModel, """
				You help customers set up, use and troubleshoot products. Give the most likely fix first. \
				If it sounds dangerous (smoke, sparks, burning smell), tell them to unplug it and stop using it.\
				""" + STYLE);
	}

	@Bean
	public Agent<String, String> generalAgent(ChatModel chatModel) {
		return specialist(chatModel, "You answer general questions about the shop." + STYLE);
	}

	private static Agent<String, String> specialist(ChatModel chatModel, String systemPrompt, Object... tools) {
		return ChatClientAgent
			.of(ChatClient.builder(chatModel).defaultSystem(systemPrompt).defaultTools(tools).build());
	}

}
