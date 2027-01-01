package com.example.support.supervisor;

import com.example.support.order.OrderTools;
import com.example.support.refund.CustomerTools;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.chatclient.ChatClientAgent;
import org.springframework.ai.agent.tools.AgentTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SupervisorConfig {

	/**
	 * Here the model is in charge: it reads the message, makes a plan, decides which
	 * specialists to call and with which question, hires helpers for the rest, and merges
	 * the answers. To the model, all of these are just tools.
	 */
	@Bean
	public Agent<String, String> supervisorAgent(ChatModel chatModel, Agent<String, String> ordersAgent,
			Agent<String, String> technicalAgent, Agent<String, String> generalAgent, PlanTool planTool,
			OrderTools orderTools, CustomerTools customerTools, ToolCallbackProvider supportSkills,
			ObjectProvider<SyncMcpToolCallbackProvider> catalog) {
		HelperTool helperTool = new HelperTool(chatModel, orderTools, customerTools, supportSkills, catalog);
		ChatClient chatClient = ChatClient.builder(chatModel).defaultSystem("""
				You lead the support team of Acme Store. The customer asks for several things at once. \
				Split the message into separate questions, give each to the right specialist, and merge their \
				answers into one reply of plain text, with at most two short sentences for each question. \
				If there are three questions or more, write down a plan first, and keep it up to date. \
				Hire a helper only for what none of the specialists can do. \
				Specialists and helpers see only what you send them: include the order number and every relevant \
				detail. Do not answer from your own knowledge: ask somebody about every question before you reply, and \
				if nobody could answer one, say so.
				Nobody on your team can grant refunds. If the customer wants one, ask them to send a separate \
				message with the order number.""")
			.defaultTools(planTool)
			.defaultToolCallbacks(AgentTools.asToolCallback(ordersAgent), AgentTools.asToolCallback(technicalAgent),
					AgentTools.asToolCallback(generalAgent), helperTool)
			.build();
		return ChatClientAgent.of(chatClient);
	}

}
