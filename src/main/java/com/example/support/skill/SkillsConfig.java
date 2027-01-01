package com.example.support.skill;

import org.springaicommunity.agent.tools.SkillsTool;

import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

/**
 * Agent skills: folders with a SKILL.md, which explain how to do something. The
 * agents always see the name and description of each skill, and load the rest when they
 * need it.
 */
@Configuration
public class SkillsConfig {

	/** Shorter than the one of the library, which is written for coding agents. */
	private static final String TOOL_DESCRIPTION = """
			Loads the procedure of Acme Store for a situation. If one of these fits the message of the customer, \
			load it before you answer, and follow it:
			%s""";

	@Bean
	public ToolCallbackProvider supportSkills() {
		return ToolCallbackProvider.from(SkillsTool.builder()
			.addSkillsResource(new ClassPathResource("skills"))
			.toolDescriptionTemplate(TOOL_DESCRIPTION)
			.build());
	}

}
