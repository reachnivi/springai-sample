package com.example.support.agent;

import java.util.stream.Stream;

import com.example.support.order.OrderTools;
import com.example.support.ticket.Ticket;
import com.example.support.ticket.Triage;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.chatclient.ChatClientAgent;
import org.springframework.ai.agent.tools.AgentTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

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

	/**
	 * @param remoteTools the logistics agent, if this application is connected to it
	 */
	@Bean
	public Agent<String, String> ordersAgent(ChatModel chatModel, OrderTools orderTools,
			ObjectProvider<ToolCallback> remoteTools) {
		Object[] tools = Stream.concat(Stream.of(orderTools), remoteTools.stream()).toArray();
		return specialist(chatModel, "orders", "Answers questions about the status, delivery and content of orders", """
				You answer questions about orders. Look them up with your tools right away, without announcing it. \
				For parcels in transit, ask logistics if you can.""", tools);
	}

	/**
	 * @param catalog the tools of the product team's MCP server, if this application is
	 * connected to it
	 * @param supportSkills procedures that the agent loads when it needs them
	 */
	@Bean
	public Agent<String, String> technicalAgent(ChatModel chatModel,
			ObjectProvider<SyncMcpToolCallbackProvider> catalog, ToolCallbackProvider supportSkills) {
		return specialist(chatModel, "technical", "Helps to set up, use and troubleshoot products", """
				You help customers set up, use and troubleshoot products. Give the most likely fix first. \
				If it sounds dangerous (smoke, sparks, burning smell), tell them to unplug it and stop using it. \
				Otherwise load the skill that fits, if there is one, or look the product up in the catalog and go by \
				its manual, if you can. Give all the steps of a skill, even if it takes more sentences.""",
				with(supportSkills, catalog));
	}

	@Bean
	public Agent<String, String> generalAgent(ChatModel chatModel,
			ObjectProvider<SyncMcpToolCallbackProvider> catalog, ToolCallbackProvider supportSkills) {
		return specialist(chatModel, "general", "Answers questions about the shop, its products, prices and stock", """
				You answer general questions about the shop and its products. Look products, prices and stock up in \
				the catalog first, if you can, and never name a product that you did not find there. Load the skill \
				that fits, if there is one, and give all its steps, even if it takes more sentences.""",
				with(supportSkills, catalog));
	}

	/**
	 * Here the model is in charge: it reads the message, decides which specialists to call,
	 * in which order and with which question, and merges their answers. To the model, each
	 * specialist is just another tool.
	 */
	@Bean
	public Agent<String, String> supervisorAgent(ChatModel chatModel, Agent<String, String> ordersAgent,
			Agent<String, String> technicalAgent, Agent<String, String> generalAgent) {
		ChatClient chatClient = ChatClient.builder(chatModel).defaultSystem("""
				You lead the support team of Acme Store. The customer asks for several things at once. \
				Split the message into separate questions, give each to the right specialist, and merge their \
				answers into one reply of at most six short sentences of plain text. \
				Specialists see only what you send them: include the order number and every relevant detail. \
				Do not answer from your own knowledge.
				Nobody on your team can grant refunds. If the customer wants one, ask them to send a separate \
				message with the order number.""")
			.defaultToolCallbacks(AgentTools.asToolCallback(ordersAgent), AgentTools.asToolCallback(technicalAgent),
					AgentTools.asToolCallback(generalAgent))
			.build();
		return ChatClientAgent.of(chatClient);
	}

	private static Object[] with(ToolCallbackProvider skills, ObjectProvider<SyncMcpToolCallbackProvider> catalog) {
		return Stream.concat(Stream.of(skills), catalog.stream()).toArray();
	}

	/**
	 * The name and description are for other agents: they become those of the tool when
	 * the specialist is used as one.
	 */
	private static Agent<String, String> specialist(ChatModel chatModel, String name, String description,
			String systemPrompt, Object... tools) {
		ChatClient chatClient = ChatClient.builder(chatModel)
			.defaultSystem(systemPrompt + STYLE)
			.defaultTools(tools)
			.build();
		return ChatClientAgent.builder(chatClient).name(name).description(description).build();
	}

}
