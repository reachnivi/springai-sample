package com.example.support.memory;

import org.springframework.ai.agent.session.SessionFeature;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.compaction.ChatModelSummarizer;
import org.springframework.ai.session.compaction.TurnCountTrigger;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MemoryConfig {

	/**
	 * In memory, so conversations end with the process. The Spring AI JDBC starter
	 * (spring-ai-starter-model-session-jdbc) provides a durable repository.
	 */
	@Bean
	public SessionService sessionService() {
		return DefaultSessionService.builder().sessionRepository(InMemorySessionRepository.builder().build()).build();
	}

	/**
	 * Loads the conversation of the session when a run starts, and stores the new messages
	 * when it completes. Long conversations are compacted: the latest turns are kept as
	 * they are, and a model summarizes the older ones.
	 */
	@Bean
	public SessionFeature memory(SessionService sessionService, ChatModel chatModel,
			@Value("${support.memory.max-turns}") int maxTurns, @Value("${support.memory.keep-turns}") int keepTurns) {
		return new SessionFeature(sessionService, new TurnCountTrigger(maxTurns),
				WindowCompactionStrategy.builder()
					.lastTurns(keepTurns)
					.summarizer(ChatModelSummarizer.builder(chatModel).build())
					.build());
	}

}
