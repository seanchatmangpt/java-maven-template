package org.acme.annotation.messaging;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a field as a correlation ID for distributed tracing.
 *
 * <p>Correlation IDs enable tracking of related messages across processes,
 * services, and time. They are essential for:
 *
 * <ul>
 *   <li>Distributed tracing — follow a request through multiple services</li>
 *   <li>Saga correlation — match requests to responses in long-running processes</li>
 *   <li>Debugging — trace message flow through logs</li>
 * </ul>
 *
 * <h2>Usage</h2>
 *
 * <p>Apply to fields in message records, state records, or process state.
 * The field should be unique per logical transaction.
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * // In a message type
 * sealed interface AtlasMsg permits AtlasMsg.SampleMsg, AtlasMsg.SessionEventMsg {
 *     @CorrelationId
 *     SessionId sessionId();
 * }
 *
 * record SampleMsg(@CorrelationId SessionId sessionId, Sample sample) implements AtlasMsg {}
 *
 * // In process state
 * @OtpProcessState
 * record SessionData(
 *     @CorrelationId SessionId id,
 *     SessionPhase phase,
 *     List<Sample> buffer
 * ) {
 *     // The id field is the correlation identifier for this session
 * }
 *
 * // In a saga state
 * @EipOrchestration(pattern = OrchestrationPattern.SAGA, correlationId = "sagaId")
 * record SagaState(
 *     @CorrelationId SagaId sagaId,
 *     SagaPhase phase,
 *     List<CompensatingAction> compensations
 * ) {}
 * }</pre>
 *
 * @see EipOrchestration
 * @see org.acme.annotation.otp.OtpMessage
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.RECORD_COMPONENT})
public @interface CorrelationId {

    /**
     * Whether the correlation ID is auto-generated.
     *
     * <p>If {@code true}, the system generates a unique ID when not provided.
     * If {@code false}, the caller must provide the ID.
     *
     * @return {@code true} if auto-generated (default: {@code false})
     */
    boolean generated() default false;
}
