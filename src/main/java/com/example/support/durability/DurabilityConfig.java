package com.example.support.durability;

import java.io.File;

import org.springframework.ai.agent.checkpoint.CheckpointFeature;
import org.springframework.ai.agent.checkpoint.FileCheckpointStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DurabilityConfig {

	/**
	 * Saves the state of a run after every node, in files, so that it survives a restart.
	 * Implement {@code CheckpointStore} to keep it in a database instead.
	 */
	@Bean
	public CheckpointFeature checkpoints(@Value("${support.checkpoints.dir}") File directory) {
		return new CheckpointFeature(new FileCheckpointStore(directory));
	}

}
