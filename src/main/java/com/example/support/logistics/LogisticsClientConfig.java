package com.example.support.logistics;

import java.time.Duration;

import org.a2aproject.sdk.client.http.A2ACardResolver;
import org.a2aproject.sdk.spec.AgentCard;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.a2a.client.A2ARemoteAgent;
import org.springframework.ai.agent.tools.AgentTools;
import org.springframework.ai.agent.tools.AttributeAwareToolCallback;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Only active when the address of the logistics agent is known. Without it, the support
 * desk works as in the previous step.
 */
@Configuration
@ConditionalOnProperty("support.logistics.url")
public class LogisticsClientConfig {

	/**
	 * An {@code Agent} once more, and a tool like the specialists of the supervisor. That
	 * it runs in another process, maybe in another language, does not show.
	 */
	@Bean
	public ToolCallback logisticsTool(@Value("${support.logistics.url}") String url) {
		// Discovery: the card says what the agent does and how to reach it
		AgentCard card = A2ACardResolver.builder().baseUrl(url).build().getAgentCard();
		Agent<ParcelQuery, String> logistics = A2ARemoteAgent.builder(card)
			.inputType(ParcelQuery.class)
			.outputType(String.class)
			.name(card.name())
			.description(card.description())
			.timeout(Duration.ofSeconds(60))
			.build();
		return new OptionalRemoteTool((AttributeAwareToolCallback) AgentTools.asToolCallback(logistics));
	}

}
