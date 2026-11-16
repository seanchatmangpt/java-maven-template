package org.acme.annotation.messaging;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Documents an orchestration pattern — EIP process coordination.
 *
 * <p>Orchestration patterns coordinate multiple processing steps, often
 * across multiple processes or services, maintaining state and handling
 * failures gracefully.
 *
 * <h2>Orchestration Patterns</h2>
 *
 * <table border="1">
 *   <caption>Orchestration Pattern Types</caption>
 *   <tr><th>Pattern</th><th>Description</th></tr>
 *   <tr><td>{@code PROCESS_MANAGER}</td><td>Coordinates complex multi-step processes</td></tr>
 *   <tr><td>{@code SCATTER_GATHER}</td><td>Broadcasts to multiple, collects responses</td></tr>
 *   <tr><td>{@code ROUTING_SLIP}</td><td>Attaches routing list to message</td></tr>
 *   <tr><td>{@code SAGA}</td><td>Manages distributed transactions with compensation</td></tr>
 * </table>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @EipPattern(category = Category.ORCHESTRATION)
 * @EipOrchestration(
 *     pattern = OrchestrationPattern.PROCESS_MANAGER,
 *     sagaStates = {"INIT", "CONFIGURED", "LIVE", "RECORDING", "CLOSED"},
 *     correlationId = "sessionId",
 *     description = "Manages telemetry session lifecycle saga"
 * )
 * @OtpProcess(stateType = SessionData.class, messageType = AtlasMsg.class)
 * record SessionData(
 *     @CorrelationId SessionId id,
 *     SessionPhase phase,
 *     List<RoutingStep> completed
 * ) {
 *     static SessionData init(SessionId sid) {
 *         return new SessionData(sid, SessionPhase.INIT, List.of());
 *     }
 * }
 * }</pre>
 *
 * @see EipPattern
 * @see CorrelationId
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface EipOrchestration {

    /**
     * Orchestration pattern types from Enterprise Integration Patterns.
     */
    enum OrchestrationPattern {
        /** Coordinates complex multi-step business processes. */
        PROCESS_MANAGER,

        /** Broadcasts to multiple recipients and collects responses. */
        SCATTER_GATHER,

        /** Attaches a routing list to a message for sequential processing. */
        ROUTING_SLIP,

        /** Manages distributed transactions with compensation actions. */
        SAGA
    }

    /**
     * The specific orchestration pattern.
     *
     * @return the orchestration pattern type
     */
    OrchestrationPattern pattern();

    /**
     * States in the process/saga lifecycle.
     *
     * @return array of state names
     */
    String[] sagaStates() default {};

    /**
     * Name of the field containing the correlation ID.
     *
     * <p>Used to correlate related messages across the process lifecycle.
     *
     * @return correlation ID field name
     */
    String correlationId() default "correlationId";

    /**
     * Human-readable description of this orchestration logic.
     *
     * @return description text
     */
    String description() default "";
}
