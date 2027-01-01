package com.example.logistics;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.a2aproject.sdk.spec.AgentCapabilities;
import org.a2aproject.sdk.spec.AgentCard;
import org.a2aproject.sdk.spec.AgentInterface;
import org.a2aproject.sdk.spec.AgentSkill;
import org.a2aproject.sdk.spec.TransportProtocol;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.a2a.server.autoconfigure.AdvertisedAgent;
import org.springframework.ai.agent.chatclient.ChatClientAgent;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LogisticsAgentConfig {

	/** An agent like any other. Nothing about it is specific to A2A. */
	@Bean
	public Agent<ParcelQuestion, String> logisticsAgent(ChatModel chatModel, CarrierTools carrierTools) {
		ChatClient chatClient = ChatClient.builder(chatModel).defaultSystem("""
				You are the logistics desk of Acme Store. You answer questions of other teams about parcels, \
				in one or two factual sentences. Check the tracking scans. Never guess a delivery time.""")
			.defaultTools(carrierTools)
			.build();
		return ChatClientAgent.builder(chatClient)
			.inputType(ParcelQuestion.class, ParcelQuestion::toPrompt)
			.build();
	}

	/**
	 * Publishes the agent: its card at {@code /.well-known/agent-card.json}, for others to
	 * discover what it does, and a JSON-RPC endpoint at the URL given in the card.
	 */
	@Bean
	public AdvertisedAgent advertisedLogisticsAgent(Agent<ParcelQuestion, String> logisticsAgent,
			ExecutorService agentExecutor, @Value("${logistics.url}") String url) {
		AgentCard card = AgentCard.builder()
			.name("logistics")
			.description("Knows where the parcel of an order is, from live tracking scans")
			.version("1.0.0")
			.supportedInterfaces(List.of(new AgentInterface(TransportProtocol.JSONRPC.asString(), url + "/a2a")))
			.capabilities(AgentCapabilities.builder().streaming(true).build())
			.defaultInputModes(List.of("application/json"))
			.defaultOutputModes(List.of("text/plain"))
			.skills(List.of(AgentSkill.builder()
				.id("track-parcel")
				.name("Track a parcel")
				.description("Answers a question about the parcel of an order")
				.tags(List.of("parcel", "tracking"))
				.build()))
			.build();
		return AdvertisedAgent.of(card, logisticsAgent, agentExecutor);
	}

	@Bean
	public ExecutorService agentExecutor() {
		return Executors.newVirtualThreadPerTaskExecutor();
	}

}
