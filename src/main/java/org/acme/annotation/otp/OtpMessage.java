package org.acme.annotation.otp;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a type as an OTP process message.
 *
 * <p>Messages are the only way processes communicate. In OTP, messages are:
 * <ul>
 *   <li>Immutable — never mutated after creation</li>
 *   <li>Asynchronous — sender never blocks</li>
 *   <li>Pattern-matchable — receiver uses pattern matching to handle variants</li>
 * </ul>
 *
 * <h2>Best Practices</h2>
 *
 * <ul>
 *   <li>Use a <b>sealed interface</b> hierarchy of records for compile-time exhaustiveness</li>
 *   <li>Include a {@link OtpMessage#correlationId()} field for request tracking</li>
 *   <li>Keep messages small — large payloads should be referenced by ID</li>
 * </ul>
 *
 * <h2>Example</h2>
 *
 * <pre>{@code
 * @OtpMessage(
 *     sealed = true,
 *     pattern = "Canonical message model for Atlas telemetry",
 *     correlationId = "sessionId"
 * )
 * sealed interface AtlasMsg permits AtlasMsg.SampleMsg, AtlasMsg.SessionEventMsg, AtlasMsg.LapEventMsg {
 *
 *     @CorrelationId
 *     SessionId sessionId();
 *
 *     record SampleMsg(@CorrelationId SessionId sessionId, Sample sample) implements AtlasMsg {}
 *
 *     record SessionEventMsg(@CorrelationId SessionId sessionId, SessionState state) implements AtlasMsg {}
 *
 *     record LapEventMsg(@CorrelationId SessionId sessionId, LapNumber lap, Timestamp beaconTs) implements AtlasMsg {}
 * }
 * }</pre>
 *
 * @see OtpProcess
 * @see org.acme.Proc
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface OtpMessage {

    /**
     * Whether this message type is a sealed hierarchy.
     *
     * <p>Sealed hierarchies enable exhaustive pattern matching in handlers,
     * ensuring all message variants are handled at compile time.
     *
     * @return {@code true} if sealed (default: {@code true})
     */
    boolean sealed() default true;

    /**
     * Description of the messaging pattern this type represents.
     *
     * @return pattern description
     */
    String pattern() default "";

    /**
     * Name of the field containing the correlation ID.
     *
     * <p>Correlation IDs enable distributed tracing across processes.
     * The field should be annotated with {@code @CorrelationId}.
     *
     * @return the correlation ID field name (default: "correlationId")
     */
    String correlationId() default "correlationId";

    /**
     * Whether this message is internal to a single supervision tree.
     *
     * <p>Internal messages should not cross supervision tree boundaries.
     * Tooling can use this to validate message flow boundaries.
     *
     * @return {@code true} if internal (default: {@code false})
     */
    boolean internal() default false;
}
