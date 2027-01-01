package com.example.support.guard;

import com.example.support.order.OrderRepository;
import com.example.support.ticket.Ticket;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.ai.agent.ExecutionContext;
import org.springframework.ai.agent.ExecutionPipeline;
import org.springframework.ai.agent.Feature;
import org.springframework.ai.agent.serialization.SerializableStorage.Key;
import org.springframework.ai.agent.tools.ToolCallInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Limits on what agents can do with tools, whatever they were talked into. Interceptors,
 * unlike listeners, can change or refuse a call. Enabled on the top-level agent, they apply
 * to every agent of the run.
 * <p>
 * Refusals are returned as tool results rather than thrown, so that the model can carry on
 * and answer. Only a model that ignores them has its run stopped.
 */
@Component
public class Guardrails implements Feature {

	/** The ticket being handled, in the storage of the top-level run. */
	public static final Key<Ticket> TICKET = Key.of("ticket", Ticket.class);

	private static final Key<Integer> TOOL_CALLS = Key.of("tool-calls", Integer.class);

	private final OrderRepository orders;

	private final int maxToolCalls;

	public Guardrails(OrderRepository orders, @Value("${support.guardrails.max-tool-calls}") int maxToolCalls) {
		this.orders = orders;
		this.maxToolCalls = maxToolCalls;
	}

	@Override
	public void install(ExecutionPipeline.Builder pipeline) {
		pipeline.installInterceptor((ToolCallInterceptor) this::limitToolCalls);
		pipeline.installInterceptor((ToolCallInterceptor) this::protectOtherCustomers);
	}

	private String limitToolCalls(ToolCallInterceptor.Joinpoint call, String tool, String arguments,
			ExecutionContext context) {
		int count = context.getRoot().getStorage().update(TOOL_CALLS, 0, calls -> calls + 1);
		if (count > 2 * this.maxToolCalls) {
			throw new IllegalStateException("Stopped: the agents keep calling tools without coming to an answer");
		}
		if (count > this.maxToolCalls) {
			return "Refused: no tool calls left for this request. Answer with what you know.";
		}
		return call.proceed(tool, arguments, context);
	}

	/**
	 * The model chooses the arguments, and the customer influences the model. So whose data
	 * it is gets checked here, against the ticket and not against anything the model said.
	 */
	private String protectOtherCustomers(ToolCallInterceptor.Joinpoint call, String tool, String arguments,
			ExecutionContext context) {
		String customerId = context.getRoot().getStorage().get(TICKET).customerId();
		JsonNode json = JsonMapper.shared().readTree(arguments);
		if (json.hasNonNull("customerId") && !json.get("customerId").asString().equals(customerId)) {
			return "Refused: this is not the customer you are talking to.";
		}
		if (json.hasNonNull("orderId")) {
			String orderId = json.get("orderId").asString();
			boolean own = this.orders.findById(orderId).filter(order -> order.customerId().equals(customerId)).isPresent();
			if (!own) {
				return "This customer has no order " + orderId;
			}
		}
		return call.proceed(tool, arguments, context);
	}

}
