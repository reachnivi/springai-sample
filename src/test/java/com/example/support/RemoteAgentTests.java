package com.example.support;

import java.io.IOException;
import java.net.ServerSocket;

import com.example.logistics.LogisticsApplication;
import com.example.support.ticket.SupportReply;
import com.example.support.ticket.Ticket;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.test.ScriptedChatModel;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.ParameterizedTypeReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Starts both applications, each with a model of its own, and lets them talk over HTTP.
 */
class RemoteAgentTests {

	private ConfigurableApplicationContext logistics;

	private ConfigurableApplicationContext support;

	@BeforeEach
	void startBoth() throws IOException {
		int port = freePort();
		this.logistics = new SpringApplicationBuilder(LogisticsApplication.class, SupportTest.ScriptedModelConfig.class)
			.properties("spring.config.name=logistics")
			.run("--server.port=" + port, "--spring.ai.model.chat=none");
		this.support = new SpringApplicationBuilder(SupportApplication.class, SupportTest.ScriptedModelConfig.class)
			.run("--support.logistics.url=http://localhost:" + port, "--support.cli.enabled=false",
					"--spring.ai.model.chat=none", "--support.checkpoints.dir=target/checkpoints", "--support.notes.dir=target/notes");
	}

	@AfterEach
	void stopBoth() {
		this.support.close();
		this.logistics.close();
	}

	@Test
	void theOrdersAgentAsksLogistics() {
		scriptOrdersAgentAskingAbout("1003");
		model(this.support).reply("It is on the van, stop 31 of 48.");
		model(this.logistics).replyWithToolCall("trackingScans", "{\"orderId\": \"1003\"}").reply("On van 12.");

		assertThat(ask("Where is 1003?")).isEqualTo("It is on the van, stop 31 of 48.");

		assertThat(model(this.logistics).getPrompts().get(0).getContents())
			.contains("About the parcel of order 1003: Where is it?");
		assertThat(model(this.logistics).lastPrompt().getInstructions().getLast().toString()).contains("van 12, stop 31");
		assertThat(model(this.support).lastPrompt().getInstructions().getLast().toString()).contains("On van 12.");
	}

	@Test
	void guardrailsApplyBeforeAnythingLeavesTheProcess() {
		scriptOrdersAgentAskingAbout("2001"); // belongs to another customer
		model(this.support).reply("I cannot find it.");

		ask("Where is 2001?");

		assertThat(model(this.logistics).getPrompts()).isEmpty();
	}

	@Test
	void theDeskSurvivesAnOutageOfLogistics() {
		this.logistics.close();
		scriptOrdersAgentAskingAbout("1003");
		model(this.support).reply("It is in transit. I have no live tracking right now.");

		assertThat(ask("Where is 1003?")).contains("no live tracking");
		assertThat(model(this.support).lastPrompt().getInstructions().getLast().toString())
			.contains("The 'logistics' agent is not available");
	}

	private void scriptOrdersAgentAskingAbout(String orderId) {
		model(this.support).reply("""
				{"category": "ORDER", "sentiment": "NEUTRAL", "orderId": null, "summary": "Where is it"}""")
			.replyWithToolCall("logistics", "{\"orderId\": \"%s\", \"question\": \"Where is it?\"}".formatted(orderId));
	}

	private String ask(String message) {
		Agent<Ticket, SupportReply> desk = this.support
			.getBeanProvider(new ParameterizedTypeReference<Agent<Ticket, SupportReply>>() {
			})
			.getObject();
		return desk.result(new Ticket("C-1", message)).output().message();
	}

	private static ScriptedChatModel model(ConfigurableApplicationContext application) {
		return application.getBean(ScriptedChatModel.class);
	}

	private static int freePort() throws IOException {
		try (ServerSocket socket = new ServerSocket(0)) {
			return socket.getLocalPort();
		}
	}

}
