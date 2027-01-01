package com.example.support;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.List;

import com.example.catalog.CatalogApplication;
import com.example.support.ticket.SupportReply;
import com.example.support.ticket.Ticket;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.ParameterizedTypeReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The support desk uses the tools of the catalog over real HTTP.
 */
class CatalogTests {

	private ConfigurableApplicationContext catalog;

	private ConfigurableApplicationContext support;

	@BeforeEach
	void startBoth() throws IOException {
		int port = freePort();
		this.catalog = new SpringApplicationBuilder(CatalogApplication.class).properties("spring.config.name=catalog")
			.run("--server.port=" + port);
		this.support = new SpringApplicationBuilder(SupportApplication.class, SupportTest.ScriptedModelConfig.class)
			.run("--spring.ai.mcp.client.enabled=true",
					"--spring.ai.mcp.client.streamable-http.connections.catalog.url=http://localhost:" + port,
					"--support.cli.enabled=false", "--spring.ai.model.chat=none",
					"--support.checkpoints.dir=target/checkpoints", "--support.notes.dir=target/notes");
	}

	@AfterEach
	void stopBoth() {
		this.support.close();
		this.catalog.close();
	}

	@Test
	void theTechnicalAgentReadsTheManual() {
		script("TECHNICAL").replyWithToolCall("catalog_searchProducts", "{\"name\": \"keyboard\"}")
			.replyWithToolCall("catalog_productManual", "{\"productId\": \"KB-7\"}")
			.reply("Hold Fn and B for three seconds.");

		assertThat(ask("My keyboard does not pair")).isEqualTo("Hold Fn and B for three seconds.");

		assertThat(model().getPrompts().get(2).getInstructions().getLast().toString()).contains("KB-7: Wireless keyboard");
		assertThat(model().lastPrompt().getInstructions().getLast().toString()).contains("until the light flashes blue");
	}

	@Test
	void theDeskSurvivesAnOutageOfTheCatalog() {
		this.catalog.close();
		script("TECHNICAL").reply("Try new batteries.");

		assertThat(ask("My keyboard does not pair")).isEqualTo("Try new batteries.");
	}

	@Test
	void theDeskSurvivesAnOutageInTheMiddleOfARun() {
		script("TECHNICAL").reply("Try new batteries.").replyWhen("You help customers", () -> {
			this.catalog.close(); // the model has seen the tools already, and now calls one
			return toolCall("catalog_searchProducts", "{\"name\": \"keyboard\"}");
		});

		assertThat(ask("My keyboard does not pair")).isEqualTo("Try new batteries.");
	}

	private static AssistantMessage toolCall(String tool, String arguments) {
		return AssistantMessage.builder()
			.toolCalls(List.of(new AssistantMessage.ToolCall("call-1", "function", tool, arguments)))
			.build();
	}

	private ScriptedChatModel script(String category) {
		return model().reply("""
				{"category": "%s", "sentiment": "NEUTRAL", "orderId": null, "summary": "A question"}"""
			.formatted(category));
	}

	private String ask(String message) {
		Agent<Ticket, SupportReply> desk = this.support
			.getBeanProvider(new ParameterizedTypeReference<Agent<Ticket, SupportReply>>() {
			})
			.getObject();
		return desk.result(new Ticket("C-1", message)).output().message();
	}

	private ScriptedChatModel model() {
		return this.support.getBean(ScriptedChatModel.class);
	}

	private static int freePort() throws IOException {
		try (ServerSocket socket = new ServerSocket(0)) {
			return socket.getLocalPort();
		}
	}

}
